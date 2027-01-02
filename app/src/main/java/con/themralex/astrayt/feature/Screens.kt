package con.themralex.astrayt.feature
import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings as SystemSettings
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.paging.compose.*
import androidx.paging.LoadState
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import con.themralex.astrayt.R
import con.themralex.astrayt.BuildConfig
import con.themralex.astrayt.core.designsystem.*
import con.themralex.astrayt.core.util.*
import con.themralex.astrayt.data.db.*
import con.themralex.astrayt.data.prefs.Settings
import con.themralex.astrayt.youtube.*
import java.io.File
import java.util.Locale

fun external(context:Context,url:String){runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}}
fun share(context:Context,videos:List<VideoEntity>){context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,videos.joinToString("\n"){UrlParser.canonical(it.ytId)})},null))}
private fun shareDownloaded(context:Context,videos:List<VideoEntity>){
    if(videos.isEmpty())return
    val uris=ArrayList(videos.map{Uri.parse(it.contentUri)})
    val types=videos.map{it.mimeType}.distinct()
    val mime=types.singleOrNull() ?: types.map{it.substringBefore('/')}.distinct().singleOrNull()?.let{"$it/*"} ?: "*/*"
    val intent=Intent(if(uris.size==1)Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply{
        type=mime
        if(uris.size==1)putExtra(Intent.EXTRA_STREAM,uris.first())else putParcelableArrayListExtra(Intent.EXTRA_STREAM,uris)
        clipData=ClipData.newUri(context.contentResolver,videos.first().title,uris.first()).apply{uris.drop(1).forEach{addItem(ClipData.Item(it))}}
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent,null))
}
fun libraryMeta(context:Context,video:VideoEntity):String=buildList {
    add(video.channelName)
    if(video.viewCount>0)add(context.getString(R.string.views_text,Formatters.views(video.viewCount)))
    if(video.uploadDateMs>0)add(android.text.format.DateUtils.getRelativeTimeSpanString(video.uploadDateMs,System.currentTimeMillis(),android.text.format.DateUtils.DAY_IN_MILLIS).toString())
    add(Formatters.bytes(video.fileSizeBytes))
}.joinToString(" · ")
@Composable fun CaptureScreen(model:CaptureModel,settings:Settings,recent:List<VideoEntity>,onPlay:(VideoEntity)->Unit) {
    val state by model.state.collectAsStateWithLifecycle();val c=SingularityTheme.colors
    val clipboard=LocalClipboardManager.current
    val short=LocalConfiguration.current.screenHeightDp<700
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.app_name),color=c.text,style=SingularityTheme.type.title,modifier=Modifier.padding(top=20.dp))
        Box(Modifier.fillMaxWidth().height(if(short)130.dp else 200.dp).background(Brush.radialGradient(listOf(c.accent.copy(alpha=.22f),Color.Transparent))),contentAlignment=Alignment.Center){BlackHoleHero(if(short)140.dp else 210.dp)}
        Text(stringResource(R.string.capture_title),color=c.text,style=SingularityTheme.type.display)
        LinkField(state.url,{model.input(it)},stringResource(R.string.paste_hint),model::openCapture)
        SingularityButton(stringResource(R.string.paste),{clipboard.getText()?.text?.let{model.input(it,true)}},Modifier.fillMaxWidth())
        if(state.url.isNotBlank())SingularityButton(stringResource(R.string.capture_open_options),model::openCapture,Modifier.fillMaxWidth(),variant="secondary")
        if(recent.isNotEmpty()){
            SectionHeader(stringResource(R.string.recent_captures))
            Column{recent.take(6).forEach{v->VideoCardCompact(v.title,"${v.channelName} · ${Formatters.duration(v.durationMs)}",v.thumbnailPath){onPlay(v)}}}
        }
        Spacer(Modifier.height(16.dp))
    }
}
@Composable internal fun CaptureOptions(model:CaptureModel,settings:Settings,state:CaptureState) {
    val c=SingularityTheme.colors
    val clipboard=LocalClipboardManager.current;val context=LocalContext.current
    val unknownLanguage=stringResource(R.string.unknown_language)
    val storagePermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->if(granted)model.enqueue()}
    fun enqueue(){if(Build.VERSION.SDK_INT<=28 && ContextCompat.checkSelfPermission(context,Manifest.permission.WRITE_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED)storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)else model.enqueue()}
    val details=state.result;val track=details?.tracks?.firstOrNull{it.id==state.trackId};val choices=details?.let{StreamPlanner.options(it,track,state.audioOnly)}.orEmpty();val selected=StreamPlanner.default(choices,state.height);val videoLink=UrlParser.parse(state.url) is YoutubeLink.Video
    Column(Modifier.fillMaxSize().padding(horizontal=20.dp)) {
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(16.dp),contentPadding=PaddingValues(bottom=16.dp)) {
            item(key="link",contentType="link"){Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
            SectionHeader(stringResource(R.string.video_link))
            LinkField(state.url,{model.input(it)},stringResource(R.string.paste_hint),{model.input(state.url,true,refresh=true)},error=state.error?.let{stringResource(Errors.string(it))},loading=state.loading)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                SingularityButton(stringResource(R.string.paste),{clipboard.getText()?.text?.let{model.input(it,true)}},Modifier.weight(1f),variant=if(state.url.isBlank())"primary"else"secondary")
                if(state.url.isNotEmpty())SingularityButton(stringResource(if(state.error!=null)R.string.retry else R.string.resolve),{model.input(state.url,true,refresh=true)},Modifier.weight(1f),variant="secondary",enabled=!state.loading)
            }
            if(state.loading){Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){AccretionRing(0f,28.dp,"indeterminate");Text(stringResource(R.string.fetching),color=c.mid,style=SingularityTheme.type.label)}}
            }}
            details?.let { d->item(key="metadata",contentType="metadata"){
                MetadataCard(d.title,d.channelName+" · "+stringResource(R.string.views_text,Formatters.views(d.viewCount)),d.thumbnail,Formatters.duration(d.durationMs))
            }}
            if(videoLink)item(key="options",contentType="options") {
                GlassCard {
                    Text(stringResource(R.string.options),color=c.text,style=SingularityTheme.type.title)
                    SegmentedToggle(listOf(stringResource(R.string.video),stringResource(R.string.audio)),if(state.audioOnly)1 else 0,{model.kind(it==1)})
                    if(details!=null)CaptureSubtitles(details,state,model)
                    SectionHeader(stringResource(R.string.audio))
                    if(state.audioOnly && selected?.extractAudio==true)Text(stringResource(R.string.embedded_audio),color=c.mid,style=SingularityTheme.type.body)
                    else if(details==null || details.tracks.isEmpty())Text(stringResource(R.string.resolve_in_queue),color=c.mid,style=SingularityTheme.type.body)
                    else if(state.prompt){Text(stringResource(R.string.audio_tracks),color=c.text,style=SingularityTheme.type.small);Text(stringResource(R.string.choose_audio),color=c.mid,style=SingularityTheme.type.body)
                        if(track?.locale?.isNotBlank()==true)Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).toggleable(value=state.remember,role=Role.Checkbox,onValueChange=model::remember).padding(vertical=12.dp,horizontal=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            Icon(if(state.remember)Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,null,tint=if(state.remember)c.accent else c.mid,modifier=Modifier.size(24.dp))
                            Column(Modifier.weight(1f)){Text(stringResource(R.string.remember_audio),color=c.text,style=SingularityTheme.type.label);Text(stringResource(R.string.remember_audio_body),color=c.mid,style=SingularityTheme.type.caption)}
                        }
                        AudioTrackSelector.sorted(details.tracks,settings.rememberedAudioLanguage ?: settings.preferredAudioLanguage).forEach { t->val locale=Locale.forLanguageTag(t.locale);LanguageRow(locale.getDisplayLanguage(locale).ifBlank{t.displayName.ifBlank{unknownLanguage}},listOf(locale.getDisplayCountry(locale),stringResource(when(t.type){"DUBBED"->R.string.dubbed;"DESCRIPTIVE"->R.string.descriptive;"ORIGINAL"->R.string.original;else->R.string.audio})).filter{it.isNotBlank()}.joinToString(" · "),t.locale,state.trackId==t.id,{model.track(t.id)})}
                    }else{Row(verticalAlignment=Alignment.CenterVertically){Text(track?.displayName?.ifBlank{Locale.forLanguageTag(track.locale).displayLanguage}?.ifBlank{stringResource(R.string.original)}.orEmpty(),color=c.mid,modifier=Modifier.weight(1f));if(details.tracks.size>1 || track==null)SingularityButton(stringResource(R.string.select_audio),model::showTracks,variant="tertiary")}}
                    if(details?.audioDiscoveryIncomplete==true){
                        Text(stringResource(R.string.audio_discovery_incomplete),color=c.warning,style=SingularityTheme.type.caption)
                        SingularityButton(stringResource(R.string.find_audio_languages),{model.input(state.url,true,refresh=true)},variant="secondary",enabled=!state.loading)
                    }
                    if(details!=null && settings.rememberedAudioLanguage!=null && details.tracks.none{it.type!="DESCRIPTIVE" && it.locale.substringBefore('-').equals(settings.rememberedAudioLanguage.substringBefore('-'),true)})Text(stringResource(R.string.remembered_audio_missing),color=c.warning,style=SingularityTheme.type.caption)
                    if(state.audioOnly)Tag(selected?.label ?: stringResource(R.string.best_audio)) else {
                        SectionHeader(stringResource(R.string.quality))
                        QualityGrid(state.height,model::height)
                        Text(stringResource(R.string.quality_fallback),color=c.mid,style=SingularityTheme.type.caption)
                        if(details!=null && (choices.maxOfOrNull{it.height} ?: 0)<720) {
                            Text(stringResource(R.string.quality_incomplete),color=c.warning,style=SingularityTheme.type.caption)
                            SingularityButton(stringResource(R.string.find_more_formats),{model.input(state.url,true,refresh=true)},variant="secondary",enabled=!state.loading)
                        }
                    }
                    if(details!=null && choices.isEmpty())Text(stringResource(R.string.formats_unavailable),color=c.warning,style=SingularityTheme.type.caption)

                }
            }
            state.playlist?.let { list->
                item(key="playlist-heading",contentType="playlist-heading"){
                    CollectionCaptureHeader(list,state,model)
                }
                itemsIndexed(list.entries.distinctBy{it.ytId},key={_,entry->"playlist-${entry.ytId}"},contentType={_,_->"playlist-video"}){index,entry->
                    CollectionCaptureEntry(index,entry,state,model)
                }
                if(list.hasMore)item(key="load-more",contentType="load-more"){SingularityButton(stringResource(R.string.load_more),{model.loadMore()},variant="secondary",loading=state.loadingMore)}
            }
        }
        if(videoLink || state.playlist!=null)Column(Modifier.fillMaxWidth().background(c.void).padding(top=12.dp,bottom=10.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                Text(if(state.audioOnly)stringResource(R.string.audio)else if(state.height==Int.MAX_VALUE && selected==null)stringResource(R.string.max)else StreamPlanner.qualityLabel(selected?.height ?: state.height),color=c.text,style=SingularityTheme.type.label)
                Text(selected?.estimatedBytes?.takeIf{it>0}?.let{Formatters.bytes(it)} ?: stringResource(R.string.unknown_size),color=c.mid,style=SingularityTheme.type.caption)
            }
            if(track!=null)Text(stringResource(R.string.selected_audio,Locale.forLanguageTag(track.locale).displayName.ifBlank{track.displayName.ifBlank{unknownLanguage}}),color=c.mid,style=SingularityTheme.type.caption,maxLines=1,overflow=TextOverflow.Ellipsis)
            SingularityButton(if(state.playlist!=null)pluralStringResource(R.plurals.playlist_download,state.selected.size,state.selected.size)else stringResource(R.string.add_to_queue),{enqueue()},Modifier.fillMaxWidth(),enabled=CapturePolicy.canEnqueue(state),loading=state.busy)
        }
    }
}
@Composable fun QueueScreen(model:QueueModel,onPlayDownload:(Long)->Unit) {
    val allRows by model.state.collectAsStateWithLifecycle();val rows=allRows.filter{it.playlistId==null};val playlists by model.playlists.collectAsStateWithLifecycle();val progress by model.progress.collectAsStateWithLifecycle();val c=SingularityTheme.colors
    var menu by remember{mutableStateOf<DownloadEntity?>(null)}
    var completedExpanded by rememberSaveable{mutableStateOf(false)}
    val pending by model.pending.collectAsStateWithLifecycle()
    val swipeThreshold=with(LocalDensity.current){96.dp.toPx()}
    val running=allRows.filter{it.state in setOf("FETCHING","DOWNLOADING","MUXING","SUBTITLES")}
    val waiting=allRows.count{it.state=="QUEUED"}
    val offline=allRows.any{it.state=="WAITING_NETWORK"}
    Column(Modifier.fillMaxSize().padding(horizontal=20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top=20.dp,bottom=4.dp),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text(stringResource(R.string.queue),color=c.text,style=SingularityTheme.type.headline)
                Text(if(allRows.isEmpty())stringResource(R.string.queue_subtitle) else if(offline)stringResource(R.string.waiting_network) else "${running.size} ${stringResource(R.string.downloading)} · "+if(waiting>0)"$waiting ${stringResource(R.string.queued)}" else "${Formatters.bytes(progress.filterKeys{id->running.any{it.id==id}}.values.sumOf{it.speed})}/s",color=c.mid,style=SingularityTheme.type.caption)
            }
            if(running.isNotEmpty()||waiting>0)SingularityIcon(Icons.Rounded.Pause,stringResource(R.string.pause_all),{model.pauseAll()})
            if(allRows.any{it.state=="PAUSED"||it.state=="FAILED"})SingularityIcon(Icons.Rounded.PlayArrow,stringResource(R.string.resume_all),{model.resumeAll()})
            if(allRows.any{it.state=="DONE"||it.state=="CANCELED"})SingularityIcon(Icons.Rounded.DoneAll,stringResource(R.string.clear_done),{model.clear()})
        }
        if(allRows.isEmpty())EmptyState(stringResource(R.string.empty_queue),stringResource(R.string.empty_queue_body))
        var heroId by rememberSaveable{mutableStateOf<Long?>(null)}
        var pinned by rememberSaveable{mutableStateOf<Long?>(null)}
        val live=setOf("DOWNLOADING","MUXING","SUBTITLES","FETCHING")
        val orbit=allRows.filter{it.state in live||it.state=="WAITING_NETWORK"||it.state=="PAUSED"}.sortedBy{it.id}
        val previous=orbit.firstOrNull{it.id==heroId}
        // A tapped satellite stays in focus; otherwise something that is actually moving wins.
        val hero=orbit.firstOrNull{it.id==pinned} ?: previous?.takeIf{it.state in live} ?: orbit.firstOrNull{it.state in live}
            ?: previous ?: orbit.firstOrNull() ?: allRows.firstOrNull{it.state=="QUEUED"}
        SideEffect{heroId=hero?.id}
        val histories=remember{mutableStateMapOf<Long,List<Long>>()}
        LaunchedEffect(progress){progress.forEach{(id,p)->if(p.speed>0)histories[id]=(histories[id].orEmpty()+p.speed).takeLast(48)}}
        if(orbit.size>1)Satellites(orbit,progress,hero?.id){pinned=it}
        LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=16.dp)) {
            if(offline)item(key="offline"){Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.accent.copy(alpha=.12f)).padding(16.dp)){
                Text(stringResource(R.string.waiting_network),color=c.accent,style=SingularityTheme.type.strong)
            }}
            hero?.let{active->item(key="black-hole"){
                val p=progress[active.id]
                key(active.id){QueueHero(active,p?.done ?: active.bytesDone,p?.total?.takeIf{it>0} ?: active.bytesTotal,
                    if(active.state=="DOWNLOADING") p?.speed ?: 0L else 0L,
                    if(active.state=="DOWNLOADING") p?.let{Formatters.duration(it.eta.coerceAtLeast(0)*1000)} else null,
                    active.id in pending,histories[active.id].orEmpty(),
                    onToggle={pinned=null;if(active.state=="PAUSED")model.resume(active.id) else model.pause(active.id)},
                    onCancel={if(active.id in pending)model.undoCancel(active.id) else model.cancelWithUndo(active.id)},
                    onOptions={menu=active})}
            }}
            items(playlists.filter{list->allRows.any{it.playlistId==list.id}},key={"collection-${it.id}"}){list->
                QueueCollection(list,allRows.filter{it.playlistId==list.id},progress,model,onPlayDownload)
            }
            val groups=listOf("DOWNLOADING","FETCHING","MUXING","SUBTITLES","QUEUED","WAITING_NETWORK","PAUSED","FAILED","DONE","CANCELED")
            groups.forEach{group->val entries=rows.filter{r->r.state==group && r.id!=hero?.id && (orbit.size<2 || orbit.none{it.id==r.id})};if(entries.isNotEmpty()){
                item(key="section-$group"){if(group=="DONE")SettingsRow(Icons.Rounded.DoneAll,stringResource(R.string.done),value=entries.size.toString(),onClick={completedExpanded=!completedExpanded}) else SectionHeader(stringResource(if(group=="FAILED")R.string.queue_problems else stateResource(group)))}
                if(group!="DONE"||completedExpanded)items(entries,key={it.id}){row->
                    val p=progress[row.id]
                    var drag by remember(row.id){mutableFloatStateOf(0f)}
                    val fraction=(p?.fraction ?: if(row.bytesTotal>0)row.bytesDone.toFloat()/row.bytesTotal else 0f).coerceIn(0f,1f)
                    val resume=row.state=="PAUSED"||row.state=="FAILED"
                    val detail=when{
                        row.id in pending->stringResource(R.string.cancel_pending)+" · "+stringResource(R.string.undo)
                        row.state=="FAILED"->stringResource(Errors.string(row.errorCode))
                        row.errorCode=="TIMELINE_DOWNLOAD"->stringResource(R.string.timeline_partial)
                        row.errorCode=="SUBTITLE_DOWNLOAD"->stringResource(R.string.subtitle_failed)
                        row.bytesTotal>0->"${Formatters.bytes(p?.done ?: row.bytesDone)} / ${Formatters.bytes(row.bytesTotal)}"
                        else->row.channelName
                    }
                    Row(Modifier.fillMaxWidth().offset{IntOffset(drag.toInt(),0)}
                        .pointerInput(row.id,row.state,swipeThreshold){detectHorizontalDragGestures(onDragEnd={if(drag < -swipeThreshold && row.state!="DONE")model.cancelWithUndo(row.id) else if(drag>swipeThreshold)model.priority(row.id);drag=0f},onDragCancel={drag=0f}){change,amount->change.consume();drag=(drag+amount).coerceIn(-swipeThreshold*1.2f,swipeThreshold*1.2f)}}
                        .pointerInput(row.id){detectTapGestures(onTap={if(row.id in pending)model.undoCancel(row.id) else if(row.state=="DONE")onPlayDownload(row.id)},onLongPress={menu=row})}
                        .padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                        Box(Modifier.width(112.dp).aspectRatio(16f/9).clip(RoundedCornerShape(12.dp)).background(c.high)){
                            coil3.compose.AsyncImage(row.thumbnailPath,null,Modifier.fillMaxSize(),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                            if(resume&&fraction>0f)Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(fraction).height(3.dp).background(c.accent))
                        }
                        Column(Modifier.weight(1f)){
                            Text(row.title,color=c.text,style=SingularityTheme.type.strong,maxLines=2,overflow=TextOverflow.Ellipsis)
                            Text(detail,color=if(row.state=="FAILED")c.error else c.mid,style=SingularityTheme.type.caption,maxLines=2,overflow=TextOverflow.Ellipsis)
                        }
                        if(row.state=="DONE")SingularityIcon(Icons.Rounded.PlayArrow,stringResource(R.string.play),{onPlayDownload(row.id)})
                        else if(resume)SingularityIcon(Icons.Rounded.Refresh,stringResource(R.string.resume),{model.resume(row.id)})
                        else SingularityIcon(Icons.Rounded.MoreVert,stringResource(R.string.options),{menu=row})
                    }
                }
            }}
        }
    }
    menu?.let{row->SingularitySheet({menu=null}){val context=LocalContext.current;if(row.state=="DONE")SingularityButton(stringResource(R.string.play),{onPlayDownload(row.id);menu=null});SingularityButton(stringResource(R.string.copy_link),{context.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("YouTube",row.url));menu=null},variant="secondary");SingularityButton(stringResource(R.string.open_youtube),{external(context,row.url);menu=null},variant="secondary");if(row.state in setOf("DONE","CANCELED"))SingularityButton(stringResource(R.string.clear_done),{model.clear();menu=null},variant="secondary")else {SingularityButton(stringResource(if(row.state in setOf("PAUSED","FAILED"))R.string.resume else R.string.pause),{if(row.state in setOf("PAUSED","FAILED"))model.resume(row.id)else model.pause(row.id);menu=null});SingularityButton(stringResource(R.string.priority),{model.priority(row.id);menu=null},variant="secondary");SingularityButton(stringResource(R.string.cancel),{model.cancel(row.id);menu=null},variant="tertiary")}}}
}
fun stateResource(state:String)=when(state){"FETCHING"->R.string.fetching;"DOWNLOADING"->R.string.downloading;"MUXING"->R.string.muxing;"SUBTITLES"->R.string.subtitle_downloading;"WAITING_NETWORK"->R.string.waiting_network;"PAUSED"->R.string.paused;"DONE"->R.string.done;"FAILED"->R.string.failed;"CANCELED"->R.string.canceled;else->R.string.queued}
@Composable fun LibraryScreen(model:LibraryModel,extras:VideoExtrasModel,onPlay:(VideoEntity,List<VideoEntity>,Boolean)->Unit,onCapture:()->Unit,onChannel:(String)->Unit) {
    val search by model.search.collectAsStateWithLifecycle()
    val all by model.all.collectAsStateWithLifecycle()
    val playlists by model.playlists.collectAsStateWithLifecycle()
    val memberships by model.memberships.collectAsStateWithLifecycle()
    var openPlaylist by rememberSaveable{mutableStateOf<Long?>(null)}
    val collectionVideos=remember(memberships,all){CollectionPolicy.groupedVideos(memberships,all)}
    val recentSearches by model.recent.collectAsStateWithLifecycle()
    val paged=model.paged.collectAsLazyPagingItems()
    val c=SingularityTheme.colors
    val context=LocalContext.current
    val haptics=LocalHapticFeedback.current
    var filter by rememberSaveable{mutableIntStateOf(0)}
    var sort by rememberSaveable{mutableIntStateOf(0)}
    var searching by rememberSaveable{mutableStateOf(false)}
    var sorting by remember{mutableStateOf(false)}
    var menu by remember{mutableStateOf<VideoEntity?>(null)}
    var deleting by remember{mutableStateOf<List<VideoEntity>>(emptyList())}
    var selected by rememberSaveable{mutableStateOf(setOf<Long>())}
    val channelList=all.groupBy{it.channelId}.entries.sortedByDescending{it.value.size}.take(12)
    val labels=listOf(stringResource(R.string.all),stringResource(R.string.videos),stringResource(R.string.audio),stringResource(R.string.unwatched))+channelList.map{it.value.first().channelName}
    val selectedChannel=channelList.getOrNull(filter-4)?.key
    val visibleCollections=playlists.filter{list->
        val videos=collectionVideos[list.id].orEmpty()
        videos.any{v->(filter!=1 || v.kind=="VIDEO") && (filter!=2 || v.kind=="AUDIO") && (filter!=3 || v.positionMs<v.durationMs*.95) && (selectedChannel==null || v.channelId==selectedChannel) && (search.isBlank() || list.title.contains(search,true) || v.title.contains(search,true) || v.channelName.contains(search,true))}
    }
    LaunchedEffect(filter,sort,selectedChannel){model.configure(when(filter){1->"VIDEO";2->"AUDIO";else->null},filter==3,if(filter>=4)selectedChannel else null,sort)}
    val opened=playlists.firstOrNull{it.id==openPlaylist}
    if(opened!=null){
        LibraryCollection(opened,collectionVideos[opened.id].orEmpty(),{openPlaylist=null},onPlay,{menu=it})
    }
    BackHandler(selected.isNotEmpty()){selected=emptySet()}
    fun select(video:VideoEntity){selected=if(video.id in selected)selected-video.id else selected+video.id}
    @Composable fun card(video:VideoEntity) {
        Box {
            VideoCard(video.title,libraryMeta(context,video),video.thumbnailPath,Formatters.duration(video.durationMs),if(video.durationMs>0)video.positionMs.toFloat()/video.durationMs else 0f,
                {if(selected.isNotEmpty())select(video)else onPlay(video,all,false)},{menu=video},onLongClick={haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress);select(video)},highlight=search,avatar=video.channelAvatarPath)
            if(selected.isNotEmpty())Box(Modifier.padding(8.dp).size(28.dp).background(if(video.id in selected)c.accent else c.top,RoundedCornerShape(8.dp)).border(1.dp,c.border,RoundedCornerShape(8.dp)).clickable{select(video)},contentAlignment=Alignment.Center){if(video.id in selected)Text("✓",color=c.void)}
        }
    }
    @Composable fun header() {
        if(visibleCollections.isNotEmpty())Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
            SectionHeader(stringResource(R.string.collections))
            visibleCollections.forEach{list->val videos=collectionVideos[list.id].orEmpty();if(videos.isNotEmpty())CollectionCard(list,videos.size,videos.firstOrNull()?.thumbnailPath.orEmpty()){openPlaylist=list.id}}
        }
        val continued=all.filter{it.standalone}.filter{it.positionMs>it.durationMs*.03 && it.positionMs<it.durationMs*.95}
        if(continued.isNotEmpty() && search.isBlank() && filter==0)Column{SectionHeader(stringResource(R.string.continue_watching));LazyRow(horizontalArrangement=Arrangement.spacedBy(12.dp)){items(continued,key={it.id},contentType={"shelf"}){v->VideoCardShelf(v.title,v.channelName,v.thumbnailPath,Formatters.duration(v.durationMs)){onPlay(v,all,false)}}}}
    }
    @Composable fun footer(){
        if(paged.loadState.refresh is LoadState.Loading)Skeleton(Modifier.fillMaxWidth().height(160.dp))
        if(paged.loadState.refresh is LoadState.Error || paged.loadState.append is LoadState.Error)SingularityButton(stringResource(R.string.retry),{paged.retry()},variant="secondary")
        Text(pluralStringResource(R.plurals.library_summary,all.size,all.size,Formatters.bytes(all.sumOf{it.fileSizeBytes})),color=c.low,style=SingularityTheme.type.caption,modifier=Modifier.padding(vertical=16.dp))
    }
    Column(Modifier.fillMaxSize().padding(horizontal=20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(Modifier.padding(top=20.dp),verticalAlignment=Alignment.CenterVertically){
            Text(if(selected.isEmpty())stringResource(R.string.library)else selected.size.toString(),color=c.text,style=SingularityTheme.type.headline,modifier=Modifier.weight(1f))
            if(selected.isNotEmpty()){
                SingularityIcon(Icons.Rounded.Share,stringResource(R.string.share),{shareDownloaded(context,all.filter{it.id in selected})})
                SingularityIcon(Icons.Rounded.Delete,stringResource(R.string.delete),{deleting=all.filter{it.id in selected}})
                SingularityIcon(Icons.Rounded.Close,stringResource(R.string.close),{selected=emptySet()})
            }else{
                SingularityIcon(Icons.Rounded.Search,stringResource(R.string.search),{searching=!searching;if(!searching)model.search("")})
                Spacer(Modifier.width(8.dp));SingularityIcon(Icons.Rounded.Sort,stringResource(R.string.sort),{sorting=true})
            }
        }
        Text(pluralStringResource(R.plurals.library_summary,all.size,all.size,Formatters.bytes(all.sumOf{it.fileSizeBytes})),color=c.mid,style=SingularityTheme.type.caption)
        if(searching){
            LinkField(search,model::search,stringResource(R.string.search),{model.rememberSearch()})
            if(search.isBlank() && recentSearches.isNotEmpty())Row(verticalAlignment=Alignment.CenterVertically){Box(Modifier.weight(1f)){FilterChipRow(recentSearches,-1,{model.search(recentSearches[it])})};SingularityIcon(Icons.Rounded.Clear,stringResource(R.string.clear),{model.clearSearches()})}
        }
        FilterChipRow(labels,filter,{filter=it})
        if(all.isNotEmpty() && visibleCollections.isEmpty() && paged.itemCount==0 && paged.loadState.refresh is LoadState.NotLoading)Text(stringResource(R.string.no_results),color=c.mid,modifier=Modifier.padding(vertical=16.dp))
        if(all.isEmpty())EmptyState(stringResource(R.string.empty_library),stringResource(R.string.empty_library_body),stringResource(R.string.capture_video),onCapture)
        BoxWithConstraints(Modifier.weight(1f)) {
            if(maxWidth>=600.dp)LazyVerticalGrid(columns=GridCells.Adaptive(340.dp),verticalArrangement=Arrangement.spacedBy(20.dp),horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                item(key="continue",span={GridItemSpan(maxLineSpan)},contentType="header"){header()}
                items(paged.itemCount,key=paged.itemKey{it.id},contentType=paged.itemContentType{it.kind}){index->paged[index]?.let{card(it)}}
                item(key="summary",span={GridItemSpan(maxLineSpan)},contentType="footer"){footer()}
            }else LazyColumn(verticalArrangement=Arrangement.spacedBy(20.dp)) {
                item(key="continue",contentType="header"){header()}
                items(paged.itemCount,key=paged.itemKey{it.id},contentType=paged.itemContentType{it.kind}){index->paged[index]?.let{card(it)}}
                item(key="summary",contentType="footer"){footer()}
            }
        }
    }
    if(sorting)SingularitySheet({sorting=false}){listOf(R.string.recent,R.string.title,R.string.duration,R.string.size,R.string.channel).forEachIndexed{i,id->SingularityButton(stringResource(id),{sort=i;sorting=false},variant=if(i==sort)"primary"else"secondary")}}
    menu?.let{v->SingularitySheet({menu=null}){SheetHeading(stringResource(R.string.options),{menu=null});Text(v.title,color=c.mid,style=SingularityTheme.type.caption,maxLines=2);listOf(R.string.play,R.string.audio_only,R.string.share,R.string.open_youtube,R.string.channel,R.string.metadata_download,R.string.subtitle_download,R.string.delete).forEach{id->OptionRow(when(id){R.string.play->Icons.Rounded.PlayArrow;R.string.audio_only->Icons.Rounded.Headphones;R.string.share->Icons.Rounded.Share;R.string.open_youtube->Icons.Rounded.OpenInNew;R.string.channel->Icons.Rounded.Person;R.string.metadata_download->Icons.Rounded.Refresh;R.string.subtitle_download->Icons.Rounded.ClosedCaption;else->Icons.Rounded.DeleteOutline},stringResource(id),{when(id){R.string.play,R.string.audio_only->onPlay(v,opened?.let{collectionVideos[it.id].orEmpty()} ?: all,id==R.string.audio_only);R.string.share->shareDownloaded(context,listOf(v));R.string.open_youtube->external(context,UrlParser.canonical(v.ytId));R.string.channel->onChannel(v.channelId);R.string.metadata_download->extras.refreshMetadata(v);R.string.subtitle_download->extras.openSubtitles(v);R.string.delete->deleting=listOf(v)};menu=null})}}}
    if(deleting.isNotEmpty())SingularityDialog(stringResource(R.string.delete),stringResource(R.string.delete_question),stringResource(R.string.delete),stringResource(R.string.cancel),{deleting.forEach{model.delete(it)};selected=selected-deleting.map{it.id}.toSet();deleting=emptyList()},{deleting=emptyList()})
}
@Composable fun ChannelScreen(id:String,all:List<VideoEntity>,onPlay:(VideoEntity,List<VideoEntity>)->Unit) {
    val rows=all.filter{it.channelId==id};val c=SingularityTheme.colors
    LazyColumn(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item(key="channel",contentType="header"){Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(rows.firstOrNull()?.dominantColor ?: 0).copy(alpha=.3f),c.void))).padding(20.dp)){val avatar=rows.firstOrNull()?.channelAvatarPath;if(!avatar.isNullOrBlank())coil3.compose.AsyncImage(avatar,null,Modifier.size(88.dp).border(1.5.dp,c.corona,CircleShape).clip(CircleShape),contentScale=androidx.compose.ui.layout.ContentScale.Crop)else BlackHoleHero(120.dp,false);Text(rows.firstOrNull()?.channelName.orEmpty(),color=c.text,style=SingularityTheme.type.headline);Text(pluralStringResource(R.plurals.library_summary,rows.size,rows.size,Formatters.bytes(rows.sumOf{it.fileSizeBytes})),color=c.mid);Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){SingularityButton(stringResource(R.string.play_all),{rows.firstOrNull()?.let{onPlay(it,rows)}});SingularityButton(stringResource(R.string.shuffle),{val shuffled=rows.shuffled();shuffled.firstOrNull()?.let{onPlay(it,shuffled)}},variant="secondary")}}}
        items(rows,key={it.id},contentType={it.kind}){v->VideoCardCompact(v.title,Formatters.duration(v.durationMs),v.thumbnailPath){onPlay(v,rows)}}
    }
}
@Composable fun LanguagePicker(selected:String,onSelect:(String)->Unit) {
    var search by remember{mutableStateOf("")};val locales=remember{val common=listOf(Locale.getDefault().language,"es","en","pt","fr","de","it","ja","ko","zh","ru","ar","hi");(common+Locale.getAvailableLocales().map{it.language}).filter{it.isNotBlank()}.distinct().map{Locale.forLanguageTag(it)}}
    LinkField(search,{search=it},stringResource(R.string.search),{})
    LazyColumn(Modifier.heightIn(max=360.dp)){items(locales.filter{it.getDisplayLanguage(it).contains(search,true)||it.displayLanguage.contains(search,true)},key={it.language},contentType={"language"}){locale->LanguageRow(locale.getDisplayLanguage(locale),locale.displayLanguage,locale.language,locale.language==selected,{onSelect(locale.language)})}}
}
@Composable fun OnboardingScreen(model:SettingsModel) {
    val settings by model.state.collectAsStateWithLifecycle();var page by rememberSaveable{mutableIntStateOf(0)};val c=SingularityTheme.colors
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){}
    BackHandler(page>0){page--}
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp),verticalArrangement=Arrangement.spacedBy(20.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        Text(stringResource(R.string.app_name),color=c.text,style=SingularityTheme.type.title,modifier=Modifier.align(Alignment.Start))
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){repeat(3){segment->AccretionProgressBar(if(segment<=page)1f else 0f,Modifier.weight(1f),3.dp)}}
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(16.dp)) {
            when(page){0->{BlackHoleHero(224.dp);Text(stringResource(R.string.welcome),color=c.text,style=SingularityTheme.type.display);Text(stringResource(R.string.welcome_body),color=c.mid,style=SingularityTheme.type.body)}
            1->{Text(stringResource(R.string.your_language),color=c.text,style=SingularityTheme.type.headline);LanguagePicker(settings.preferredAudioLanguage){language->model.change{it.copy(preferredAudioLanguage=language)}};SectionHeader(stringResource(R.string.max_quality));Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf(720,1080,Int.MAX_VALUE).forEach{q->QualityChip(if(q==Int.MAX_VALUE)stringResource(R.string.max)else "${q}p","",settings.defaultMaxQuality==q,{model.change{it.copy(defaultMaxQuality=q)}})}}}
            2->{BlackHoleHero(160.dp);Text(stringResource(R.string.notifications_title),color=c.text,style=SingularityTheme.type.headline);Text(stringResource(R.string.notifications_body),color=c.mid,style=SingularityTheme.type.body);if(Build.VERSION.SDK_INT>=33)SingularityButton(stringResource(R.string.allow_notifications),{permission.launch(Manifest.permission.POST_NOTIFICATIONS)},variant="secondary")}}
        }
        SingularityButton(stringResource(if(page==2)R.string.enter else R.string.next),{if(page<2)page++ else model.change{it.copy(onboardingDone=true)}},Modifier.fillMaxWidth())
    }
}

@Composable private fun PageHeading(title:String,subtitle:String) {
    Column(Modifier.fillMaxWidth().padding(top=24.dp,bottom=20.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        Text(title,color=SingularityTheme.colors.text,style=SingularityTheme.type.headline)
        Text(subtitle,color=SingularityTheme.colors.mid,style=SingularityTheme.type.body)
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun QualityGrid(selected:Int,onSelect:(Int)->Unit,heights:List<Int> = StreamPlanner.commonHeights) {
    val columns=if(LocalDensity.current.fontScale>1.3f)2 else 4
    FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp),maxItemsInEachRow=columns) {
        heights.distinct().sorted().forEach{height->QualityChip(when(height){1440->"2K";2160->"4K";else->"${height}p"},"",selected==height,{onSelect(height)},Modifier.weight(1f))}
    }
    if(selected==Int.MAX_VALUE)Tag(stringResource(R.string.max))
}
