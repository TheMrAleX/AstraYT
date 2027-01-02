package con.themralex.astrayt.feature
import androidx.lifecycle.*
import androidx.paging.cachedIn
import androidx.compose.runtime.Immutable
import con.themralex.astrayt.R
import con.themralex.astrayt.BuildConfig
import con.themralex.astrayt.core.util.Errors
import con.themralex.astrayt.core.util.ReleaseAsset
import con.themralex.astrayt.core.util.ReleaseAssetSelector
import con.themralex.astrayt.data.db.*
import con.themralex.astrayt.data.prefs.*
import con.themralex.astrayt.download.*
import con.themralex.astrayt.youtube.*
import con.themralex.astrayt.feature.player.Playback
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*
import okhttp3.*
import javax.inject.Inject

abstract class ScreenModel:ViewModel() {
    val effects=Channel<Int>(Channel.BUFFERED)
    protected val handler=CoroutineExceptionHandler{_,error->effects.trySend(Errors.string(Errors.code(error)))}
    fun work(block:suspend CoroutineScope.()->Unit)=viewModelScope.launch(handler,block=block)
}
@Immutable data class CaptureState(val url:String="",val loading:Boolean=false,val result:VideoDetails?=null,val playlist:ResolvedLink.Playlist?=null,val selected:Set<String> = emptySet(),val error:String?=null,val audioOnly:Boolean=false,val trackId:String?=null,val height:Int=1080,val prompt:Boolean=false,val remember:Boolean=false,val busy:Boolean=false,val loadingMore:Boolean=false,val modalOpen:Boolean=false,val trackExplicit:Boolean=false,val subtitleId:String?=null,val rememberSubtitles:Boolean=false,val subtitleExplicit:Boolean=false,val entryHeights:Map<String,Int> = emptyMap(),val grouped:Boolean=true,val collectionName:String="")
@HiltViewModel class CaptureModel @Inject constructor(private val saved:SavedStateHandle,private val backend:YoutubeBackend,private val prefs:Preferences,private val dao:AstraDao,private val downloads:DownloadManager):ScreenModel() {
    private val _state=MutableStateFlow(CaptureState(url=saved["url"] ?: ""))
    val state=_state.asStateFlow()
    private var fetch:Job?=null
    private var heightChosen=false
    init {work{val p=prefs.flow.first();if(!heightChosen)_state.value=_state.value.copy(height=if(prefs.metered())p.mobileMaxQuality else p.defaultMaxQuality)};if(_state.value.url.isNotBlank())input(_state.value.url)}
    fun input(url:String,immediate:Boolean=false,refresh:Boolean=false){if(_state.value.busy)return;val previous=_state.value.takeIf{refresh && UrlParser.parse(it.url)==UrlParser.parse(url)};saved["url"]=url;fetch?.cancel();_state.value=CaptureState(url=url,height=_state.value.height,audioOnly=_state.value.audioOnly,modalOpen=_state.value.modalOpen || (url.isNotBlank() && (immediate || UrlParser.parse(url)!=null)));if(url.isBlank())return
        fetch=work {
            if(!immediate)delay(400)
            if(UrlParser.parse(url)==null){_state.value=_state.value.copy(error="URL");return@work}
            _state.value=_state.value.copy(loading=true)
            try {val link=UrlParser.parse(url);when(val resolved=if(refresh && link is YoutubeLink.Video)ResolvedLink.Video(backend.refreshStreams(link.id))else backend.resolve(url)) {
                is ResolvedLink.Video->{val p=prefs.flow.first();val remembered=p.rememberedAudioLanguage ?: dao.channelLanguage(resolved.details.channelId);val selected=AudioTrackSelector.select(resolved.details.tracks,p.preferredAudioLanguage,remembered,p.autoPickDubbed,p.askWhenAlternatives)
                    val oldTrack=previous?.result?.tracks?.firstOrNull{it.id==previous.trackId}
                    val refreshed=AudioTrackSelector.afterRefresh(resolved.details.tracks,selected,oldTrack,previous?.trackExplicit==true,previous?.prompt==true)
                    val unavailable=previous?.trackExplicit==true && oldTrack!=null && refreshed.track==null
                    val sameChoice=refreshed.track?.id==previous?.trackId
                    val subtitle=SubtitlePolicy.restore(resolved.details.subtitles,p.subtitleLanguage,previous?.subtitleExplicit==true,previous?.subtitleId)
                    _state.value=_state.value.copy(loading=false,result=resolved.details,subtitleId=subtitle?.id,subtitleExplicit=previous?.subtitleExplicit==true,rememberSubtitles=previous?.rememberSubtitles ?: false,trackId=refreshed.track?.id,prompt=refreshed.prompt,trackExplicit=previous?.trackExplicit==true && !unavailable,remember=sameChoice && (previous?.remember ?: false),error=if(unavailable)"AUDIO_UNAVAILABLE"else null)}
                is ResolvedLink.Playlist->_state.value=_state.value.copy(loading=false,playlist=resolved,collectionName=resolved.title,selected=resolved.entries.map{it.ytId}.toSet())
            }}catch(e:TimeoutCancellationException){_state.value=_state.value.copy(loading=false,error="TIMEOUT")}catch(e:CancellationException){throw e}catch(e:Exception){_state.value=_state.value.copy(loading=false,error=Errors.code(e))}
        }
    }
    fun dismissCapture(){if(!_state.value.busy){fetch?.cancel();_state.value=_state.value.copy(modalOpen=false,loading=false)}}
    fun openCapture(){if(_state.value.url.isNotBlank() && _state.value.result==null && _state.value.playlist==null)input(_state.value.url,true)else _state.value=_state.value.copy(modalOpen=true)}
    fun track(id:String){_state.value=_state.value.copy(trackId=id,trackExplicit=true,error=null)}
    fun subtitle(id:String?){_state.value=_state.value.copy(subtitleId=id,subtitleExplicit=true)}
    fun rememberSubtitles(value:Boolean){_state.value=_state.value.copy(rememberSubtitles=value)}
    fun kind(audio:Boolean){_state.value=_state.value.copy(audioOnly=audio)}
    fun height(height:Int){heightChosen=true;_state.value=_state.value.copy(height=height,entryHeights=emptyMap())}
    fun entryHeight(id:String,height:Int){_state.value=_state.value.copy(entryHeights=_state.value.entryHeights+(id to height))}
    fun grouped(value:Boolean){_state.value=_state.value.copy(grouped=value)}
    fun collectionName(value:String){_state.value=_state.value.copy(collectionName=value)}
    fun remember(value:Boolean){_state.value=_state.value.copy(remember=value)}
    fun showTracks(){_state.value=_state.value.copy(prompt=true)}
    fun select(id:String){_state.value=_state.value.copy(selected=if(id in _state.value.selected)_state.value.selected-id else _state.value.selected+id)}
    fun selectAll(){_state.value=_state.value.copy(selected=_state.value.playlist?.entries?.map{it.ytId}?.toSet().orEmpty())}
    fun loadMore()=work {
        val current=_state.value
        val playlist=current.playlist ?: return@work
        if(current.loadingMore || !playlist.hasMore || current.busy)return@work
        _state.value=current.copy(loadingMore=true)
        try {
            val next=backend.morePlaylist(playlist.url)
            if(_state.value.playlist?.url!=playlist.url)return@work
            val latest=_state.value
            val selected=if(playlist.entries.all{it.ytId in latest.selected})latest.selected+next.entries.map{it.ytId}else latest.selected
            _state.value=_state.value.copy(playlist=playlist.copy(entries=(playlist.entries+next.entries).distinctBy{it.ytId},hasMore=next.hasMore),selected=selected)
        }finally{_state.value=_state.value.copy(loadingMore=false)}
    }
    fun enqueue()=work {
        val state=_state.value;if(!CapturePolicy.canEnqueue(state))return@work;fetch?.cancel();_state.value=state.copy(busy=true)
        try {
            if(state.playlist!=null){
                downloads.enqueueCollection(state.playlist,state.playlist.entries.filter{it.ytId in state.selected},state.height,state.entryHeights,state.audioOnly,state.collectionName,state.grouped)
            }
            else {
                val link=UrlParser.parse(state.url) as? YoutubeLink.Video ?: return@work
                val d=state.result;val t=d?.tracks?.firstOrNull{it.id==state.trackId}
                downloads.enqueue(link.id,state.height,state.audioOnly,d?.takeIf{it.videos.isNotEmpty() || it.tracks.isNotEmpty()},state.trackId.takeIf{state.trackExplicit},subtitle=d?.subtitles?.firstOrNull{it.id==state.subtitleId}.takeIf{state.subtitleExplicit},subtitleExplicit=state.subtitleExplicit)
                if(state.rememberSubtitles)prefs.update{it.copy(subtitleLanguage=d?.subtitles?.firstOrNull{it.id==state.subtitleId}?.language)}
                if(state.remember && t!=null && t.locale.isNotBlank())prefs.update{it.copy(rememberedAudioLanguage=t.locale)}
            }
            fetch?.cancel();saved["url"]="";_state.value=CaptureState(height=state.height,audioOnly=state.audioOnly);effects.send(R.string.added_queue)
        }finally{_state.value=_state.value.copy(busy=false)}
    }
}
@HiltViewModel class QueueModel @Inject constructor(dao:AstraDao,val manager:DownloadManager):ScreenModel() {
    val state=dao.downloads().stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),emptyList())
    val playlists=dao.playlists().stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),emptyList())
    fun pauseCollection(id:Long)=work{manager.pauseCollection(id)}
    fun resumeCollection(id:Long)=work{manager.resumeCollection(id)}
    fun cancelCollection(id:Long)=work{manager.cancelCollection(id)}
    private val _expanded=MutableStateFlow<Set<Long>>(emptySet())
    val expanded=_expanded.asStateFlow()
    fun openCollection(id:Long){_expanded.value=_expanded.value+id}
    fun toggleCollection(id:Long){_expanded.value=if(id in _expanded.value)_expanded.value-id else _expanded.value+id}
    val progress=manager.progress
    private val _pending=MutableStateFlow(setOf<Long>())
    val pending=_pending.asStateFlow()
    private val undoJobs=mutableMapOf<Long,Job>()
    fun cancelWithUndo(id:Long){undoJobs.remove(id)?.cancel();_pending.value=_pending.value+id;undoJobs[id]=work{delay(4000);manager.cancel(id);_pending.value=_pending.value-id;undoJobs.remove(id)}}
    fun undoCancel(id:Long){undoJobs.remove(id)?.cancel();_pending.value=_pending.value-id}
    init{work{manager.initialize()}}
    fun pause(id:Long)=work{manager.pause(id)}
    fun resume(id:Long)=work{manager.resume(id)}
    fun cancel(id:Long)=work{manager.cancel(id)}
    fun priority(id:Long)=work{manager.prioritize(id)}
    fun pauseAll()=work{manager.pauseAll()}
    fun resumeAll()=work{manager.resumeAll()}
    fun clear()=work{manager.clearFinished()}
}
@HiltViewModel class LibraryModel @Inject constructor(private val dao:AstraDao,private val storage:MediaStorage,private val prefs:Preferences):ScreenModel() {
    val playlists=dao.playlists().stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),emptyList())
    val memberships=dao.playlistEntries().stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),emptyList())
    private val query=MutableStateFlow("")
    val search=query.asStateFlow()
    val state=query.debounce(150).flatMapLatest{q->val tokens=q.split(Regex("[^\\p{L}\\p{N}]+" )).filter{it.isNotBlank()};if(tokens.isEmpty())dao.videos()else dao.search(tokens.joinToString(" AND "){"\"${it.replace("\"", "")}\"*"})}.stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),emptyList())
    private data class Filter(val kind:String?=null,val unwatched:Boolean=false,val channel:String?=null,val sort:Int=0)
    private val filter=MutableStateFlow(Filter())
    val recent=prefs.flow.map{it.recentSearches}.stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),emptyList())
    val paged=combine(query,filter){query,filter->query to filter}.debounce(150).flatMapLatest{(text,filter)->
        val tokens=text.split(Regex("""[^\p{L}\p{N}]+""")).filter{it.isNotBlank()}
        val where=mutableListOf<String>("videos.standalone = 1");val args=mutableListOf<Any>()
        val join=if(tokens.isEmpty())""else" JOIN video_fts ON videos.id=video_fts.rowid"
        if(tokens.isNotEmpty()){where.add("video_fts MATCH ?");args.add(tokens.joinToString(" AND "){"\"$it\"*"})}
        filter.kind?.let{where.add("videos.kind = ?");args.add(it)}
        if(filter.unwatched)where.add("positionMs < durationMs * 0.95")
        filter.channel?.let{where.add("channelId = ?");args.add(it)}
        val order=when(filter.sort){1->"title COLLATE NOCASE ASC";2->"durationMs DESC";3->"fileSizeBytes DESC";4->"channelName COLLATE NOCASE ASC";else->"addedAtMs DESC"}
        val sql="SELECT videos.* FROM videos"+join+(if(where.isEmpty())""else" WHERE "+where.joinToString(" AND "))+" ORDER BY "+order
        androidx.paging.Pager(androidx.paging.PagingConfig(pageSize=20,enablePlaceholders=false)){dao.pagingQuery(androidx.sqlite.db.SimpleSQLiteQuery(sql,args.toTypedArray()))}.flow
    }.cachedIn(viewModelScope)
    fun configure(kind:String?,unwatched:Boolean,channel:String?,sort:Int){filter.value=Filter(kind,unwatched,channel,sort)}
    fun clearSearches()=work{prefs.update{it.copy(recentSearches=emptyList())}}
    val all=dao.videos().stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),emptyList())
    init{work{storage.pruneMissing()}}
    fun search(text:String){query.value=text}
    fun rememberSearch()=work{val q=query.value.trim();if(q.isNotBlank())prefs.update{it.copy(recentSearches=(listOf(q)+it.recentSearches).distinct().take(8))}}
    fun delete(video:VideoEntity)=work{storage.delete(video)}
}
@HiltViewModel class SettingsModel @Inject constructor(private val prefs:Preferences,private val dao:AstraDao,val updates:con.themralex.astrayt.update.AppUpdates,private val saved:SavedStateHandle):ScreenModel() {
    val state=prefs.flow.stateIn(viewModelScope,SharingStarted.Eagerly,Settings())
    val channels=dao.channels().stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),emptyList())
    val update=updates.state.stateIn(viewModelScope,SharingStarted.Eagerly,con.themralex.astrayt.update.AppUpdateState())
    val checking=updates.check
    private val _updateDialog=MutableStateFlow(false);val updateDialog=_updateDialog.asStateFlow()
    private val _installError=MutableStateFlow(false);val installError=_installError.asStateFlow()
    init{work{updates.initialize();updates.check()}}
    fun change(transform:(Settings)->Settings)=work{prefs.update(transform)}
    fun forget(id:String)=work{dao.forget(id)}
    fun checkInBackground()=work{updates.check()}
    fun checkUpdate(){_updateDialog.value=true;_installError.value=false;work{updates.check(manual=true)}}
    fun openUpdate(){_updateDialog.value=true;_installError.value=false}
    fun closeUpdate(){_updateDialog.value=false}
    fun dismissUpdate()=work{updates.dismiss()}
    fun downloadUpdate(){saved["autoInstallTag"]=update.value.release?.tag;_installError.value=false;work{updates.startDownload()}}
    fun cancelUpdate()=work{saved["autoInstallTag"]=null;updates.cancelDownload()}
    fun consumeAutoInstall(tag:String?):Boolean {if(tag==null || saved.get<String>("autoInstallTag")!=tag)return false;saved["autoInstallTag"]=null;return true}
    fun installationFailed(){_installError.value=true;_updateDialog.value=true}
    fun clearCache(context:android.content.Context)=work{withContext(Dispatchers.IO){coil3.SingletonImageLoader.get(context).diskCache?.clear();coil3.SingletonImageLoader.get(context).memoryCache?.clear()};effects.send(R.string.cache_cleared)}
}
@HiltViewModel class MainModel @Inject constructor(val playback:Playback,private val downloads:DownloadManager,private val dao:AstraDao):ScreenModel() {
    init{work{downloads.initialize()}}
    fun play(video:VideoEntity,playlist:List<VideoEntity>,audioOnly:Boolean=false)=work{playback.play(video,playlist.ifEmpty{listOf(video)},audioOnly)}
    fun playDownloaded(id:Long)=work{val row=dao.download(id) ?: return@work;val all=dao.allVideos();all.firstOrNull{it.ytId==row.ytId}?.let{playback.play(it,all)}}
    fun addSubtitle(uri:android.net.Uri)=work{playback.addSubtitle(uri)}
    fun toggle()=work{playback.toggle()}
    fun close()=work{playback.close()}
    fun save()=work{playback.save()}
}
