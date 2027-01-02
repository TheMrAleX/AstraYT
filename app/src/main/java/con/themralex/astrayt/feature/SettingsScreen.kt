package con.themralex.astrayt.feature

import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import android.content.Intent
import android.provider.Settings as SystemSettings
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import con.themralex.astrayt.BuildConfig
import con.themralex.astrayt.R
import con.themralex.astrayt.core.designsystem.*
import con.themralex.astrayt.core.util.Formatters
import con.themralex.astrayt.data.db.VideoEntity
import java.util.Locale

@Composable fun SettingsScreen(model:SettingsModel,all:List<VideoEntity>) {
    val settings by model.state.collectAsStateWithLifecycle()
    val channels by model.channels.collectAsStateWithLifecycle()
    val update by model.update.collectAsStateWithLifecycle()
    val checking by model.checking.collectAsStateWithLifecycle()
    val motion=SingularityTheme.motion.enabled
    val c=SingularityTheme.colors
    val context=LocalContext.current
    val storedBytes=remember(all){all.sumOf{it.fileSizeBytes}}
    var sheet by rememberSaveable{mutableStateOf<String?>(null)}
    var page by rememberSaveable { mutableStateOf("home") }
    val stateHolder = rememberSaveableStateHolder()
    val titles = mapOf("appearance" to stringResource(R.string.appearance), "audio" to stringResource(R.string.settings_audio),
        "subtitles" to stringResource(R.string.subtitles), "downloads" to stringResource(R.string.downloads),
        "sponsorblock" to stringResource(R.string.timeline_settings), "storage" to stringResource(R.string.storage), "about" to stringResource(R.string.about))
    BackHandler(page != "home" && sheet == null) { page = "home" }
    AnimatedContent(page, modifier = Modifier.fillMaxSize(), transitionSpec = {
        val duration = if (motion) 220 else 0
        (fadeIn(tween(duration)) + slideInHorizontally(tween(duration)) { if(targetState == "home") -it/12 else it/12 }) togetherWith
            fadeOut(tween(duration / 2))
    }, label = "settings-page") { destination ->
    stateHolder.SaveableStateProvider(destination) {
    Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally){
        Row(Modifier.widthIn(max=640.dp).fillMaxWidth().padding(horizontal=16.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            if(destination!="home")Box(Modifier.clip(CircleShape).background(c.high)){SingularityIcon(Icons.Rounded.ArrowBack,stringResource(R.string.back),{page="home"})}
            Column(Modifier.weight(1f).padding(start=4.dp,top=8.dp)){
                Text(if(destination=="home")stringResource(R.string.settings)else titles[destination].orEmpty(),color=c.text,style=if(destination=="home")SingularityTheme.type.headline else SingularityTheme.type.title)
                if(destination=="home")Text("AstraYT · "+stringResource(R.string.settings_files,all.size),color=c.mid,style=SingularityTheme.type.caption)
            }
        }

    LazyColumn(Modifier.widthIn(max=640.dp).fillMaxWidth().weight(1f),contentPadding=PaddingValues(start=20.dp,end=20.dp,top=12.dp,bottom=24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        if(destination=="home") {
            item(key="personal",contentType="settings-group") {
                SettingsGroup(title=stringResource(R.string.settings_personal)) {
                    SettingsEntry(SettingsIcons.appearance,stringResource(R.string.appearance),subtitle=stringResource(R.string.appearance_short),onClick={page="appearance"})
                    SettingDivider()
                    SettingsEntry(SettingsIcons.audio,stringResource(R.string.settings_audio),subtitle=Locale.forLanguageTag(settings.preferredAudioLanguage).displayName,onClick={page="audio"})
                    SettingDivider()
                    SettingsEntry(SettingsIcons.subtitles,stringResource(R.string.subtitles),subtitle=settings.subtitleLanguage?.let{Locale.forLanguageTag(it).displayLanguage} ?: stringResource(R.string.subtitles_off),onClick={page="subtitles"})
                }
            }
            item(key="management",contentType="settings-group") {
                SettingsGroup(title=stringResource(R.string.settings_manage)) {
                    SettingsEntry(SettingsIcons.downloads,stringResource(R.string.downloads),subtitle=stringResource(R.string.quality_summary,qualityLabel(settings.defaultMaxQuality),qualityLabel(settings.mobileMaxQuality)),onClick={page="downloads"})
                    SettingDivider()
                    SettingsEntry(SettingsIcons.cuts,stringResource(R.string.timeline_settings),subtitle=stringResource(segmentLabels[segmentMode(settings)]),onClick={page="sponsorblock"})
                    SettingDivider()
                    SettingsEntry(SettingsIcons.storage,stringResource(R.string.storage),subtitle=stringResource(R.string.settings_library_size,Formatters.bytes(storedBytes)),onClick={page="storage"})
                }
            }
        item(key="identity",contentType="identity"){
            SettingsGroup("AstraYT"){
                SettingsEntry(SettingsIcons.update,stringResource(R.string.updates),subtitle=when{checking.checking->stringResource(R.string.update_checking);update.stage=="READY"->stringResource(R.string.update_ready,update.release?.version.orEmpty());update.busy->stringResource(R.string.update_downloading,update.release?.version.orEmpty());update.available!=null->stringResource(R.string.update_banner_title,update.available!!.version);else->stringResource(R.string.settings_auto_updates)},onClick={model.checkUpdate()})
                if(checking.checking || update.busy)IndeterminateProgressLine()
                SettingDivider()
                SettingsEntry(SettingsIcons.about,stringResource(R.string.about),value=BuildConfig.VERSION_NAME,onClick={page="about"})
            }
        }
        }
        if(destination=="appearance")item(key="appearance",contentType="settings-group"){
            SettingsGroup {
                SettingToggle(stringResource(R.string.amoled),stringResource(R.string.settings_amoled_body),settings.amoledPureBlack){v->model.change{it.copy(amoledPureBlack=v)}}
                SettingDivider()
                SettingToggle(stringResource(R.string.animations),stringResource(R.string.settings_motion_body),settings.animationsEnabled){v->model.change{it.copy(animationsEnabled=v)}}
            }
        }
        if(destination=="audio")item(key="audio",contentType="settings-group"){
            Column(verticalArrangement=Arrangement.spacedBy(20.dp)){
                SettingsGroup(stringResource(R.string.sec_language)){
                    SettingsEntry(null,stringResource(R.string.preferred_language),value=Locale.forLanguageTag(settings.preferredAudioLanguage).displayName,onClick={sheet="language"})
                    SettingDivider()
                    Column(Modifier.padding(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                        Text(stringResource(R.string.dub_mode),color=c.text,style=SingularityTheme.type.strong)
                        Segmented(listOf(R.string.dub_ask,R.string.dub_dubbed,R.string.dub_original).map{stringResource(it)},if(settings.askWhenAlternatives)0 else if(settings.autoPickDubbed)1 else 2){i->model.change{it.copy(askWhenAlternatives=i==0,autoPickDubbed=i==1)}}
                    }
                    settings.rememberedAudioLanguage?.let{language->SettingDivider();SettingsEntry(null,stringResource(R.string.remembered_audio),subtitle=Locale.forLanguageTag(language).displayName,trailing={SingularityIcon(Icons.Rounded.Close,stringResource(R.string.forget_audio),{model.change{it.copy(rememberedAudioLanguage=null)}})})}
                    SettingDivider()
                    SettingsEntry(null,stringResource(R.string.remembered_channels),value=channels.size.toString(),onClick={sheet="channels"})
                }
                SettingsGroup(stringResource(R.string.sec_playback)){
                    SettingToggle(stringResource(R.string.setting_autoplay),stringResource(R.string.setting_autoplay_body),settings.autoplayNext){v->model.change{it.copy(autoplayNext=v)}}
                }
            }
        }
        if(destination=="subtitles")item(key="subtitles",contentType="settings-group"){
            SettingsGroup {
                SettingsEntry(null,stringResource(R.string.subtitle_remembered),value=settings.subtitleLanguage?.let{Locale.forLanguageTag(it).displayLanguage} ?: stringResource(R.string.subtitles_off),onClick={sheet="subtitle-language"})
                Text(stringResource(R.string.subtitle_settings_body),color=c.mid,style=SingularityTheme.type.label,modifier=Modifier.padding(bottom=8.dp))
            }
        }
        if(destination=="downloads")item(key="downloads",contentType="settings-group"){
            Column(verticalArrangement=Arrangement.spacedBy(20.dp)){
                SettingsGroup(stringResource(R.string.sec_quality)){
                    SettingsEntry(null,stringResource(R.string.wifi_quality),value=qualityLabel(settings.defaultMaxQuality),onClick={sheet="quality"})
                    SettingDivider()
                    SettingsEntry(null,stringResource(R.string.mobile_quality),value=qualityLabel(settings.mobileMaxQuality),onClick={sheet="mobile-quality"})
                }
                SettingsGroup(stringResource(R.string.sec_network)){
                    SettingToggle(stringResource(R.string.wifi_only),stringResource(R.string.settings_wifi_body),settings.wifiOnly){v->model.change{it.copy(wifiOnly=v)}}
                }
                SettingsGroup(stringResource(R.string.sec_advanced)){
                    SettingNumber(stringResource(R.string.concurrent),stringResource(R.string.settings_concurrent_body),settings.maxConcurrentDownloads,1..5){v->model.change{it.copy(maxConcurrentDownloads=v)}}
                    SettingDivider()
                    SettingNumber(stringResource(R.string.connections),stringResource(R.string.settings_connections_body),settings.connectionsPerStream,1..6){v->model.change{it.copy(connectionsPerStream=v)}}
                    SettingDivider()
                    SettingsEntry(null,stringResource(R.string.battery),onClick={runCatching{context.startActivity(Intent(SystemSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))}})
                }
            }
        }
        if(destination=="sponsorblock")item(key="sponsorblock",contentType="settings-group"){
            SettingsGroup {
                SettingToggle(stringResource(R.string.chapter_recognition),stringResource(R.string.chapter_recognition_body),settings.chapterRecognitionEnabled){v->model.change{it.copy(chapterRecognitionEnabled=v)}}
                SettingDivider()
                SettingDivider()
                Column(Modifier.padding(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(stringResource(R.string.seg_title),color=c.text,style=SingularityTheme.type.strong)
                    Segmented(segmentLabels.map{stringResource(it)},segmentMode(settings)){m->model.change{it.copy(sponsorRecognitionEnabled=m>0,sponsorSkipEnabled=m==2,sponsorBlockEnabled=m==3)}}
                    if(segmentMode(settings)==3)Text(stringResource(R.string.sponsorblock_cuts),color=c.mid,style=SingularityTheme.type.label)
                }
                if(segmentMode(settings)>0){
                    listOf("sponsor" to R.string.sb_sponsor,"intro" to R.string.sb_intro,"outro" to R.string.sb_outro,"selfpromo" to R.string.sb_selfpromo,"interaction" to R.string.sb_interaction,"music_offtopic" to R.string.sb_music,"preview" to R.string.sb_preview,"filler" to R.string.sb_filler).forEach{(key,label)->
                        SettingDivider()
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                            Box(Modifier.size(8.dp).background(Color(con.themralex.astrayt.timeline.TimelinePolicy.colors.getValue(key)),CircleShape))
                            Box(Modifier.weight(1f)){SettingToggle(stringResource(label),"",key in settings.sponsorBlockCategories){v->model.change{it.copy(sponsorBlockCategories=if(v)it.sponsorBlockCategories+key else it.sponsorBlockCategories-key)}}}
                        }
                    }
                }
            }
        }
        if(destination=="storage")item(key="storage",contentType="settings-group"){
            val free=remember{android.os.StatFs(android.os.Environment.getExternalStorageDirectory().path).availableBytes}
            val audioBytes=remember(all){all.filter{it.mimeType.startsWith("audio")}.sumOf{it.fileSizeBytes}}
            Column(verticalArrangement=Arrangement.spacedBy(20.dp)){
                SettingsGroup{
                    Column(Modifier.padding(vertical=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                        Text(Formatters.bytes(storedBytes),color=c.text,style=SingularityTheme.type.display)
                        Text(stringResource(R.string.free_space,Formatters.bytes(free)),color=c.mid,style=SingularityTheme.type.label)
                        Row(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(c.high)){
                            val whole=(storedBytes+free).coerceAtLeast(1L).toFloat()
                            val video=(storedBytes-audioBytes)/whole;val audio=audioBytes/whole
                            if(video>0f)Box(Modifier.weight(video).fillMaxHeight().background(c.accent))
                            if(audio>0f)Box(Modifier.weight(audio).fillMaxHeight().background(c.corona))
                            if(1f-video-audio>0f)Spacer(Modifier.weight(1f-video-audio))
                        }
                        Text(stringResource(R.string.video_audio,Formatters.bytes(storedBytes-audioBytes),Formatters.bytes(audioBytes)),color=c.mid,style=SingularityTheme.type.label)
                    }
                }
                SettingsGroup(stringResource(R.string.sec_data)){
                    SettingsEntry(null,stringResource(R.string.clear_cache),subtitle=stringResource(R.string.settings_cache_body),onClick={model.clearCache(context)})
                    SettingDivider()
                    SettingsEntry(null,stringResource(R.string.clear_history),subtitle=settings.recentSearches.size.toString(),onClick={model.change{it.copy(recentSearches=emptyList())}})
                    SettingDivider()
                    SettingsEntry(null,stringResource(R.string.folder),subtitle="Movies/AstraYT · Music/AstraYT")
                }
            }
        }
        if(destination=="about")item(key="about",contentType="settings-group"){
            SettingsGroup {
                SettingsEntry(null,stringResource(R.string.repository),onClick={external(context,"https://github.com/${BuildConfig.GITHUB_REPOSITORY}")})
                SettingDivider()
                SettingsEntry(null,stringResource(R.string.licenses),subtitle="NewPipeExtractor · GPL-3.0",onClick={external(context,"https://github.com/${BuildConfig.GITHUB_REPOSITORY}/blob/main/LICENSE")})
                Text(stringResource(R.string.legal),color=c.mid,style=SingularityTheme.type.label,modifier=Modifier.padding(vertical=12.dp))
            }
        }
    }
    }
    }
    }
    sheet?.let{kind->SingularitySheet({sheet=null}){
        if(!kind.endsWith("quality"))SheetHeading(stringResource(when(kind){"language"->R.string.preferred_language;"subtitle-language"->R.string.subtitles;else->R.string.remembered_channels}),{sheet=null})
        when(kind){
        "language"->LanguagePicker(settings.preferredAudioLanguage){language->model.change{it.copy(preferredAudioLanguage=language,rememberedAudioLanguage=null)};sheet=null}
        "subtitle-language"-> {SettingsEntry(null,stringResource(R.string.subtitles_off),onClick={model.change{it.copy(subtitleLanguage=null)};sheet=null});LanguagePicker(settings.subtitleLanguage ?: settings.preferredAudioLanguage){language->model.change{it.copy(subtitleLanguage=language)};sheet=null}}
        "quality","mobile-quality"->{
            val mobile=kind=="mobile-quality"
            SheetHeading(stringResource(if(mobile)R.string.mobile_quality else R.string.wifi_quality),{sheet=null})
            val values=listOf(360,480,720,1080,Int.MAX_VALUE)
            ChoiceGrid(values.map{qualityLabel(it)},values.indexOf(if(mobile)settings.mobileMaxQuality else settings.defaultMaxQuality)){i->model.change{if(mobile)it.copy(mobileMaxQuality=values[i]) else it.copy(defaultMaxQuality=values[i])};sheet=null}
        }
        "channels"->if(channels.isEmpty())Text(stringResource(R.string.empty_channels),color=c.mid)else channels.forEach{pref->SettingsEntry(null,all.firstOrNull{it.channelId==pref.channelId}?.channelName ?: pref.channelId.substringAfterLast('/'),subtitle=Locale.forLanguageTag(pref.languageTag).displayName,trailing={SingularityIcon(Icons.Rounded.Delete,stringResource(R.string.delete),{model.forget(pref.channelId)})})}
    }}}
}
@Composable private fun SettingsGroup(title:String="",content:@Composable ColumnScope.()->Unit) {
    val c=SingularityTheme.colors
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        if(title.isNotBlank())Text(title,color=c.text,style=SingularityTheme.type.title.copy(fontSize=17.sp),modifier=Modifier.padding(top=4.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface).padding(horizontal=16.dp,vertical=2.dp),content=content)
    }
}
@Composable private fun SettingDivider(){Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha=.06f)))}
@Composable private fun SettingToggle(title:String,subtitle:String,checked:Boolean,onChange:(Boolean)->Unit) {
    val c=SingularityTheme.colors;val haptic=LocalHapticFeedback.current
    val thumb by androidx.compose.animation.core.animateDpAsState(if(checked)19.dp else 3.dp,label="thumb")
    Row(Modifier.fillMaxWidth().heightIn(min=52.dp).toggleable(checked,role=Role.Switch){haptic.performHapticFeedback(HapticFeedbackType.ContextClick);onChange(it)}.padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){Text(title,color=c.text,style=SingularityTheme.type.body);if(subtitle.isNotBlank())Text(subtitle,color=c.mid,style=SingularityTheme.type.caption)}
        Box(Modifier.size(40.dp,24.dp).clip(CircleShape).background(if(checked)c.accent else Color.White.copy(alpha=.15f))){
            Box(Modifier.offset(x=thumb,y=3.dp).size(18.dp).clip(CircleShape).background(Color.White))
        }
    }
}
@Composable private fun Segmented(labels:List<String>,selected:Int,onSelect:(Int)->Unit) {
    val c=SingularityTheme.colors
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(c.void).padding(4.dp).selectableGroup()){
        labels.forEachIndexed{i,label->
            Box(Modifier.weight(1f).heightIn(min=40.dp).clip(CircleShape).background(if(i==selected)c.accent else Color.Transparent)
                .selectable(i==selected,role=Role.RadioButton){onSelect(i)},contentAlignment=Alignment.Center){
                Text(label,color=if(i==selected)Color(0xFF1C0D02) else c.mid,style=SingularityTheme.type.caption,maxLines=1)
            }
        }
    }
}
@Composable private fun SettingNumber(title:String,subtitle:String,value:Int,range:IntRange,onChange:(Int)->Unit) {
    val c=SingularityTheme.colors
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical=14.dp)) {
        val stacked=maxWidth<300.dp || LocalDensity.current.fontScale>1.2f
        val text: @Composable (Modifier)->Unit = { modifier ->
            Column(modifier,verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Text(title,color=c.text,style=SingularityTheme.type.body)
                Text(subtitle,color=c.mid,style=SingularityTheme.type.label)
            }
        }
        val control: @Composable ()->Unit = {
            Row(Modifier.clip(RoundedCornerShape(12.dp)).background(c.high).border(1.dp,c.hairline,RoundedCornerShape(12.dp)),verticalAlignment=Alignment.CenterVertically) {
                SingularityIcon(Icons.Rounded.Remove,stringResource(R.string.settings_decrease,title),{onChange((value-1).coerceIn(range))},enabled=value>range.first)
                Text(value.toString(),color=c.text,style=SingularityTheme.type.strong.copy(fontFeatureSettings="tnum"),modifier=Modifier.widthIn(min=24.dp),textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                SingularityIcon(Icons.Rounded.Add,stringResource(R.string.settings_increase,title),{onChange((value+1).coerceIn(range))},enabled=value<range.last)
            }
        }
        if(stacked)Column(verticalArrangement=Arrangement.spacedBy(12.dp)){text(Modifier);control()}
        else Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)){text(Modifier.weight(1f));control()}
    }
}

@Composable private fun SettingsEntry(icon:ImageVector?,title:String,subtitle:String="",value:String="",onClick:(()->Unit)?=null,trailing:(@Composable ()->Unit)?=null) {
    val c=SingularityTheme.colors
    Row(Modifier.fillMaxWidth().heightIn(min=52.dp)
        .then(if(onClick!=null)Modifier.clickable(role=Role.Button,onClick=onClick)else Modifier)
        .padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        if(icon!=null)Icon(icon,null,tint=c.mid,modifier=Modifier.size(20.dp))
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
            Text(title,color=c.text,style=SingularityTheme.type.body)
            if(subtitle.isNotBlank())Text(subtitle,color=c.mid,style=SingularityTheme.type.caption)
        }
        if(value.isNotBlank())Text(value,color=c.mid,style=SingularityTheme.type.label,maxLines=1,modifier=Modifier.widthIn(max=140.dp))
        if(trailing!=null)trailing()else if(onClick!=null)Icon(Icons.Rounded.ChevronRight,null,tint=c.low,modifier=Modifier.size(18.dp))
    }
}

private val segmentLabels=listOf(R.string.seg_none,R.string.seg_mark,R.string.seg_skip,R.string.seg_cut)
private fun segmentMode(s:con.themralex.astrayt.data.prefs.Settings)=if(s.sponsorBlockEnabled)3 else if(!s.sponsorRecognitionEnabled)0 else if(s.sponsorSkipEnabled)2 else 1
@Composable private fun qualityLabel(q:Int)=if(q==Int.MAX_VALUE)stringResource(R.string.max) else "${q}p"
