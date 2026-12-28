package com.hayalos.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.KeyEvent as NativeKey
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject

internal data class HayExamQuestion(val id:String,val group:String,val exam:String,val section:String,val stem:String,val options:List<String>,val correct:Int,val note:String,val source:String,val imageUrl:String="",val videoUrl:String="",val scene:String="")
/** Zero-based original session indexes; includes unanswered items. */
internal fun hayExamReviewIndices(correct:List<Int>,answers:List<Int>):List<Int> =
    correct.indices.filter{answers.getOrNull(it)!=correct[it]}

internal object HayExamBank {
    fun parse(raw:String):List<HayExamQuestion>{
        val a=JSONArray(raw);require(a.length() in 1..5000){"1–5000 soru gerekli."}
        return (0 until a.length()).map{i->val j=a.getJSONObject(i);val opts=j.getJSONArray("options");val list=(0 until opts.length()).map{opts.getString(it).take(1500)};val answer=j.getInt("correct");val stem=j.getString("stem").take(4000);require(list.size in 2..6&&answer in list.indices&&stem.isNotBlank()&&list.all{it.isNotBlank()}&&list.distinct().size==list.size){"Geçersiz soru: "+(i+1)}
            HayExamQuestion(j.optString("id","q-"+i),j.optString("group","İçe aktarılan"),j.optString("exam","Özel test"),j.optString("section","Genel"),stem,list,answer,j.optString("note").take(3000),j.optString("source","Kullanıcının dosyası"),hayExamMediaUrl(j.optString("imageUrl")),hayExamMediaUrl(j.optString("videoUrl")),hayExamMediaScene(j.optString("scene")) )
        }.distinctBy{it.id}
    }
    fun math():List<HayExamQuestion> = (1..240).map{i->
        val a=i%29+3;val b=i%17+2;val c=i%9+2
        val type=(i-1)%6
        val (question,answer,explanation)=when(type){
            0->Triple("$a + $b × $c işleminin sonucu kaçtır?",a+b*c,"Önce çarpma: "+b+" × "+c+" = "+(b*c)+", sonra "+a+" eklenir.")
            1->Triple("$c × x + $b = "+(c*a+b)+" denkleminde x kaçtır?",a,"Her iki taraftan "+b+" çıkar ve "+c+" ile böl.")
            2->Triple("Kenarları $a cm ve $b cm olan dikdörtgenin alanı kaç cm²?",a*b,"Alan = kısa kenar × uzun kenar.")
            3->Triple((a*10).toString()+" sayısının %"+(c*10)+" kadarı kaçtır?",a*c,"Sayıyı yüzde oranıyla çarp: "+(a*10)+" × "+(c*10)+" / 100.")
            4->Triple("$a, "+(a+b)+", "+(a+2*b)+", ? örüntüsünün sonraki terimi nedir?",a+3*b,"Her terime "+b+" ekleniyor.")
            else->Triple("$c adet eşit pakette toplam "+(a*c)+" kalem vardır. Bir pakette kaç kalem vardır?",a,"Toplamı paket sayısına böl.")
        }
        val opts=listOf(answer,answer+c,answer+b+c,answer+b+c+a).shuffled(kotlin.random.Random(i*37))
        HayExamQuestion("math-"+i,"Matematik","Matematik Deneme "+((i-1)/20+1),listOf("İşlem önceliği","Denklemler","Geometri","Yüzdeler","Örüntüler","Problemler")[type],question,opts.map{it.toString()},opts.indexOf(answer),explanation,"HayBook • özgün işlem alıştırması")
    }
    fun load(c:Context):List<HayExamQuestion>{
        val native=parse(c.assets.open("haybook/ehliyet.json").bufferedReader().use{it.readText()})
        val imported=if(!HayBookCustomQuestions.allowed(c))emptyList() else runCatching{parse(android.util.AtomicFile(java.io.File(c.filesDir,"haybook_exam_import.json")).readFully().toString(Charsets.UTF_8)).map{it.copy(id="user-"+it.id,group="İçe aktarılan",source="Kullanıcı dosyası")}}.getOrDefault(emptyList())
        return native+hayExamVisualQuestions()+math()+if(HayBookCustomQuestions.allowed(c)) imported+HayBookCustomQuestions.load(c) else emptyList()
    }
    data class ImportReview(val raw:String,val count:Int,val existingHash:String?,val remoteMediaCount:Int)
    private fun bankFile(c:Context)=android.util.AtomicFile(java.io.File(c.filesDir,"haybook_exam_import.json"))
    private fun boundedRead(input:java.io.InputStream):String=input.use{
        val out=java.io.ByteArrayOutputStream();val buf=ByteArray(8192)
        while(true){val n=it.read(buf);if(n<0)break;require(out.size()+n<=5_000_000){"Dosya çok büyük."};out.write(buf,0,n)}
        out.toString("UTF-8")
    }
    private fun existingHash(c:Context):String? {
        val target=bankFile(c)
        if(!target.baseFile.exists()&&!java.io.File(target.baseFile.path+".bak").exists())return null
        val data=boundedRead(target.openRead())
        return java.security.MessageDigest.getInstance("SHA-256").digest(data.toByteArray(Charsets.UTF_8))
            .joinToString(""){"%02x".format(it.toInt() and 255)}
    }
    private fun validated(raw:String):List<HayExamQuestion>{
        require(raw.length<=5_000_000&&raw.toByteArray(Charsets.UTF_8).size<=5_000_000)
        val root=JSONArray(raw)
        require(root.length() in 1..5000)
        for(i in 0 until root.length()){
            val q=root.getJSONObject(i)
            require(q.opt("stem") is String && q.opt("correct") is Int){"Soru ve doğru cevap türü geçersiz: ${i+1}"}
            val options=q.getJSONArray("options")
            require(options.length() in 2..6&&(0 until options.length()).all{options.get(it) is String}){"Şık türü geçersiz: ${i+1}"}
            listOf("id","group","exam","section","note","source","imageUrl","videoUrl","scene").forEach{k->
                require(!q.has(k)||q.opt(k) is String){"Geçersiz metin alanı: ${i+1}"}
            }
        }
        val records=parse(raw)
        require(records.size==root.length()&&records.all{it.id.isNotBlank()&&it.id.length<=160}){"Soru kimlikleri benzersiz ve geçerli olmalı."}
        return records
    }
    @Synchronized fun inspectImport(c:Context,u:Uri):ImportReview{
        require(HayBookCustomQuestions.allowed(c)){"Yalnız ana kullanıcı."}
        val raw=c.contentResolver.openInputStream(u)?.let(::boundedRead)?:error("Dosya açılamadı.")
        val parsed=validated(raw)
        return ImportReview(raw,parsed.size,existingHash(c),parsed.count{it.imageUrl.isNotBlank()||it.videoUrl.isNotBlank()})
    }
    @Synchronized fun applyImport(c:Context,review:ImportReview){
        require(HayBookCustomQuestions.allowed(c))
        require(existingHash(c)==review.existingHash){"Özel banka değişmiş; dosyayı yeniden incele."}
        val parsed=validated(review.raw)
        require(parsed.size==review.count&&parsed.count{it.imageUrl.isNotBlank()||it.videoUrl.isNotBlank()}==review.remoteMediaCount)
        require(HayBookCustomQuestions.allowed(c))
        val target=bankFile(c);val stream=target.startWrite()
        try{stream.write(review.raw.toByteArray(Charsets.UTF_8));target.finishWrite(stream)}catch(e:Throwable){target.failWrite(stream);throw e}
    }
}
private fun examOpen(ctx:Context,url:String){runCatching{ctx.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}}
@Composable internal fun HayBookExamPage(onBack:()->Unit,onPdf:(DrivingSource)->Unit){
    val ctx=LocalContext.current
    val profile=AdvancedPrefs.get(ctx).profile
    key(profile){HayBookExamSession(profile,onBack,onPdf)}
}
@Composable private fun HayBookExamSession(profile:HayalProfile,onBack:()->Unit,onPdf:(DrivingSource)->Unit){
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    fun stillCurrent()=AdvancedPrefs.get(ctx).profile==profile
    val prefs=remember(profile){HayExamReviewPolicy.preferenceName(profile.name)?.let{ctx.getSharedPreferences(it,Context.MODE_PRIVATE)}}
    var bank by remember{mutableStateOf<List<HayExamQuestion>>(emptyList())}
    var bankLoaded by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    var attemptId by rememberSaveable { mutableStateOf("") }
    var attemptOwner by rememberSaveable { mutableStateOf(false) }
    val currentOwner=profile==HayalProfile.MAIN&&stillCurrent()
    LaunchedEffect(currentOwner){if(!currentOwner)attemptOwner=false}
    var learningDashboard by remember{mutableStateOf(false)}
    var questionEditor by remember{mutableStateOf(false)}
    var pendingQuestionImport by remember{mutableStateOf<HayExamBank.ImportReview?>(null)}
    var questionImportBusy by remember{mutableStateOf(false)}
    LaunchedEffect(currentOwner){if(!currentOwner){questionEditor=false;pendingQuestionImport=null}}
    var group by rememberSaveable{mutableStateOf("Ehliyet")}
    var section by rememberSaveable{mutableStateOf("Tümü")}
    var practice by rememberSaveable{mutableStateOf(true)}
    var active by rememberSaveable{mutableStateOf(false)}
    var result by rememberSaveable{mutableStateOf(false)}
    var sessionIds by rememberSaveable(stateSaver = listSaver(save = { it }, restore = { it.toList() })) { mutableStateOf<List<String>>(emptyList()) }
    var answerList by rememberSaveable(stateSaver = listSaver(save = { it }, restore = { it.toList() })) { mutableStateOf<List<Int>>(emptyList()) }
    var confidenceEnabled by rememberSaveable{mutableStateOf(false)}
    var sessionConfidence by rememberSaveable{mutableStateOf(false)}
    var confidence by rememberSaveable(stateSaver=listSaver(save={it},restore={it.toList()})){mutableStateOf<List<Int>>(emptyList())}
    var flags by rememberSaveable(stateSaver = listSaver(save = { it }, restore = { it.toList() })) { mutableStateOf<List<Int>>(emptyList()) }
    var index by rememberSaveable{mutableIntStateOf(0)}
    var deadline by rememberSaveable{mutableLongStateOf(0)}
    var now by remember{mutableLongStateOf(android.os.SystemClock.elapsedRealtime())}
    var confirm by rememberSaveable{mutableStateOf(false)}
    var history by remember{mutableStateOf(prefs?.getString("history","").orEmpty())}
    var drivingResults by remember{mutableStateOf(prefs?.getString("driving_last10","").orEmpty())}
    var wrong by remember{mutableStateOf(prefs?.getStringSet("wrong",emptySet()).orEmpty().toSet())}
    var leitnerEnabled by remember(profile){mutableStateOf(HayBookLeitnerStore.enabled(ctx,profile.name))}
    var leitnerSnapshot by remember(profile){mutableStateOf(HayBookLeitnerStore.read(ctx,profile.name))}
    var leitnerClock by remember(profile){mutableLongStateOf(System.currentTimeMillis())}
    var leitnerResetConfirm by remember(profile){mutableStateOf(false)}
    var leitnerMessage by rememberSaveable{mutableStateOf("")}
    var sessionLeitnerKey by rememberSaveable{mutableStateOf("")}
    var sessionLeitnerEnabled by rememberSaveable{mutableStateOf(false)}
    LaunchedEffect(active,leitnerEnabled,profile){
        if(!active&&leitnerEnabled){
            while(stillCurrent()&&HayBookLeitnerStore.enabled(ctx,profile.name)){
                leitnerClock=System.currentTimeMillis()
                delay(60_000L)
            }
        }
    }
    val first=remember{FocusRequester()}
    fun reloadBank(){if(!stillCurrent())return;scope.launch{try{bank=withContext(Dispatchers.IO){HayExamBank.load(ctx)};error=""}catch(c:CancellationException){throw c}catch(e:Exception){error=e.message.orEmpty()}}}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null&&stillCurrent()&&HayBookCustomQuestions.allowed(ctx)&&!questionImportBusy)scope.launch{
            questionImportBusy=true
            try{
                val review=withContext(Dispatchers.IO){HayExamBank.inspectImport(ctx,uri)}
                if(stillCurrent()&&HayBookCustomQuestions.allowed(ctx)){pendingQuestionImport=review;error=""}
            }catch(c:CancellationException){throw c}catch(e:Exception){error=e.message.orEmpty()}
            finally{questionImportBusy=false}
        }
    }
    LaunchedEffect(currentOwner){
        bankLoaded=false
        if(!currentOwner)bank=bank.filter{HayExamReviewPolicy.canAccess(profile.name,it.group)}
        try{bank=withContext(Dispatchers.IO){HayExamBank.load(ctx)};bankLoaded=true}catch(c:CancellationException){throw c}catch(e:Exception){error=e.message.orEmpty()}
    }
    val visibleBank=remember(bank,profile){bank.filter{HayExamReviewPolicy.canAccess(profile.name,it.group)}}
    val byId=remember(visibleBank){visibleBank.associateBy{it.id}}
    val sessionComplete=remember(byId,sessionIds,answerList){sessionIds.isNotEmpty()&&sessionIds.size==answerList.size&&sessionIds.distinct().size==sessionIds.size&&sessionIds.all{it in byId}}
    // Missing questions must never shift the remaining answers onto other questions.
    val questions=remember(byId,sessionIds,sessionComplete){if(sessionComplete)sessionIds.map{byId.getValue(it)}else emptyList()}
    LaunchedEffect(bankLoaded,active,sessionComplete) {
        if(bankLoaded&&active&&!sessionComplete){
            active=false;result=false;confirm=false;sessionIds=emptyList();answerList=emptyList();flags=emptyList();index=0
            error="Soru bankası değiştiği için önceki oturum güvenle geri yüklenemedi. Yeni bir sınav başlatın; eski sonuçlarınız korundu."
        }
    }
    val q=questions.getOrNull(index)
    val reviewIndices=remember(questions,answerList,result){if(result)hayExamReviewIndices(questions.map{it.correct},answerList)else emptyList()}
    val confidenceSummary=remember(questions,answerList,confidence,result,sessionConfidence){
        if(result&&sessionConfidence)HayExamConfidencePolicy.summarize(questions.map{it.correct},answerList,confidence) else emptyList()
    }
    val topicMap=remember(questions,answerList,result){
        if(result) HayExamTopicMap.summarize(questions.map{HayExamTopicItem(it.group,it.section,it.correct)},answerList) else emptyList()
    }
    var topicPage by remember(sessionIds,result){mutableIntStateOf(0)}
    var reviewLimit by remember{mutableIntStateOf(20)}
    val topicPages=remember(topicMap){topicMap.chunked(4)}
    val left=((deadline-now).coerceAtLeast(0)+999)/1000
    fun finish(){if(!stillCurrent()||result||!active||!sessionComplete||questions.isEmpty())return
        val correct=questions.indices.count{answerList.getOrNull(it)==questions[it].correct}
        val wrongCount=questions.indices.count{(answerList.getOrNull(it)?:-1)>=0&&answerList[it]!=questions[it].correct}
        val missed=questions.indices.filter{answerList.getOrNull(it)!=questions[it].correct}.map{questions[it].id}.toSet()
        wrong=(wrong-questions.map{it.id}.toSet())+missed
        history=(java.text.DateFormat.getDateTimeInstance().format(java.util.Date())+" • "+group+" • "+correct+"/"+questions.size+" doğru, "+wrongCount+" yanlış\n"+history).take(6000)
        if(group=="Ehliyet"&&!practice){val score=correct*100/questions.size;val line=java.text.DateFormat.getDateTimeInstance().format(java.util.Date())+" • "+(if(questions.map{it.exam}.distinct().size>1)"Karma ehliyet denemesi" else questions.first().exam)+" • "+score+"/100 • "+correct+" doğru, "+wrongCount+" yanlış, "+(questions.size-correct-wrongCount)+" boş • "+(if(score>=70)"Başarılı" else "Tekrar çalış");drivingResults=(listOf(line)+drivingResults.lines().filter{it.isNotBlank()}).take(10).joinToString("\n")}
        if(stillCurrent())prefs?.edit()?.putString("history",history)?.putString("driving_last10",drivingResults)?.putStringSet("wrong",wrong)?.apply()
        if(attemptOwner&&HayBookLearningStats.allowed(ctx))HayBookLearningStats.recordAttempt(ctx,
            HayBookLearningPolicy.Attempt(attemptId,System.currentTimeMillis(),group.trim().take(80),practice,correct,wrongCount,questions.size))
        if(practice&&sessionLeitnerEnabled&&leitnerEnabled&&stillCurrent()&&HayBookLeitnerStore.enabled(ctx,profile.name)){
            if(answerList.none{it>=0})leitnerMessage="Tekrar planına eklenen cevap yok; boş sorular değiştirilmedi."
            else{
                val outcome=HayBookLeitnerStore.record(ctx,profile.name,attemptId,questions,answerList,sessionLeitnerKey,System.currentTimeMillis())
                leitnerMessage=when{
                    outcome==null->"Aralıklı tekrar planı güncellenemedi; mevcut plan korundu."
                    outcome.duplicate->"Bu çalışma oturumu tekrar planına zaten işlendi."
                    outcome.skipped>0->"${outcome.updated} soru planlandı; ${outcome.skipped} yeni soru yer sınırından eklenemedi."
                    else->"${outcome.updated} cevap tekrar planına işlendi."
                }
                leitnerSnapshot=HayBookLeitnerStore.read(ctx,profile.name)
            }
        }
        result=true;confirm=false
    }
    fun start(list:List<HayExamQuestion>,minutes:Int,learn:Boolean){if(!stillCurrent()||list.isEmpty()||list.any{!HayExamReviewPolicy.canAccess(profile.name,it.group)||byId[it.id]!=it}||list.map{it.id}.distinct().size!=list.size)return;leitnerMessage="";sessionLeitnerEnabled=learn&&leitnerEnabled&&HayBookLeitnerStore.enabled(ctx,profile.name);sessionLeitnerKey=if(sessionLeitnerEnabled)HayBookLeitnerStore.sessionKey(list).orEmpty() else "";attemptId=java.util.UUID.randomUUID().toString();attemptOwner=HayBookLearningStats.allowed(ctx);sessionIds=list.map{it.id};answerList=List(list.size){-1};sessionConfidence=confidenceEnabled;confidence=List(list.size){0};flags=emptyList();index=0;practice=learn;now=android.os.SystemClock.elapsedRealtime();deadline=if(learn)0 else now+minutes*60000L;active=true;result=false}
    fun startDriving(){val quotas=linkedMapOf("İlk Yardım" to 12,"Trafik ve Çevre" to 23,"Araç Tekniği" to 9,"Trafik Adabı" to 6);val selected=quotas.flatMap{(section,count)->bank.filter{it.group=="Ehliyet"&&it.section==section}.shuffled().take(count)};if(selected.size!=50){error="50 soruluk sınav için soru bankası eksik.";return};group="Ehliyet";start(selected.shuffled(),45,false)}
    fun back(){when{leitnerResetConfirm->leitnerResetConfirm=false;pendingQuestionImport!=null&&!questionImportBusy->pendingQuestionImport=null;confirm->confirm=false;active&&!result->confirm=true;active->{active=false;result=false};else->onBack()}}
    fun choose(i:Int){if(!stillCurrent()||result||q==null||i !in q.options.indices||index !in answerList.indices||(practice&&answerList[index]>=0))return;answerList=answerList.toMutableList().also{it[index]=i}}
    fun step(n:Int){if(stillCurrent()&&questions.isNotEmpty())index=(index+n).coerceIn(0,questions.lastIndex)}
    var readingQuestion by remember{mutableStateOf(false)}
    val speech=remember{BookSpeech(ctx,""){_,_,done,msg->if(done||msg.isNotBlank()){readingQuestion=false;if(msg.isNotBlank())error=msg}}}
    DisposableEffect(speech){onDispose{speech.close()}}
    var autoSpeak by rememberSaveable{mutableStateOf(false)}
    fun readQuestion(){
        if(!stillCurrent())return
        val question=q?:return
        val body="Soru "+(index+1)+". "+question.stem+". "+question.options.mapIndexed{i,opt->" "+('A'+i)+" şıkkı. "+opt}.joinToString(". ")
        readingQuestion=speech.speak(body,0,.92f,"tr-TR","",1f,false)
        if(!readingQuestion)error=speech.status
    }
    var mediaPlaying by remember(q?.id){mutableStateOf(false)}
    val (voice,toggleVoice)=rememberHayVoice(active&&sessionComplete&&!result&&!confirm,readingQuestion||mediaPlaying,strictExam=true){ alternatives ->
        val heard=alternatives.firstOrNull().orEmpty()
        val choice=hayExamChoice(heard,q?.options.orEmpty())
        when{
            choice!=null&&!result&&!confirm->{choose(choice);true}
            hayExamNext(heard)&&!result&&!confirm->{step(1);true}
            hayExamPrev(heard)&&!result&&!confirm->{step(-1);true}
            else->false
        }
    }
    fun listenExam(){if(!stillCurrent())return;if(!voice.enabled){speech.stop();readingQuestion=false};toggleVoice()}
    LaunchedEffect(active,index,result,confirm,autoSpeak,speech.ready){
        speech.stop();readingQuestion=false
        if(active&&!result&&!confirm&&autoSpeak&&speech.ready)readQuestion()
        if(!active||result){voice.enabled=false;voice.status="Mikrofon kapalı"}
    }
    if(currentOwner)pendingQuestionImport?.let{review->
        HayalDialogFocusGuard("haybook_exam_import_preview")
        AlertDialog(onDismissRequest={if(!questionImportBusy)pendingQuestionImport=null},
            title={Text("Soru bankası önizlemesi")},
            text={Text("${review.count} benzersiz soru doğrulandı. ${review.remoteMediaCount} soru HTTPS medyası içerebilir. Onay, önceki içe aktarılan bankanın yerine geçer. Kendi testlerin ve resmî kaynaklar korunur.")},
            confirmButton={TextButton(enabled=!questionImportBusy,onClick={
                if(!stillCurrent()||!HayBookCustomQuestions.allowed(ctx))return@TextButton
                questionImportBusy=true
                scope.launch{
                    try{withContext(Dispatchers.IO){HayExamBank.applyImport(ctx,review)};pendingQuestionImport=null;reloadBank()}
                    catch(c:CancellationException){throw c}catch(e:Exception){error=e.message.orEmpty();pendingQuestionImport=null}
                    finally{questionImportBusy=false}
                }
            }){Text("İçe aktar")}},
            dismissButton={TextButton(enabled=!questionImportBusy,onClick={pendingQuestionImport=null}){Text("Vazgeç")}})
    }
    BackHandler{back()}
    LaunchedEffect(active,result,practice,deadline,bank){if(active&&!result&&!practice&&bank.isNotEmpty())while(true){now=android.os.SystemClock.elapsedRealtime();if(now>=deadline){finish();break};delay(250)}}
    LaunchedEffect(active,result,index){withFrameNanos{};if(HayalFocusHub.dialogStack.depth()==0)first.safeRequest()}
    val examFocusSection=if(active)"haybook_exam_active" else "haybook_exam_hub_$group"
    CompositionLocalProvider(LocalFocusSection provides examFocusSection){
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF39271C),Color(0xFF171413),Color(0xFF0A0D10)))).onPreviewKeyEvent{e->
        val k=e.nativeKeyEvent.keyCode
        val handles=active&&(k in NativeKey.KEYCODE_F1..NativeKey.KEYCODE_F12 || k in setOf(NativeKey.KEYCODE_VOICE_ASSIST,NativeKey.KEYCODE_MEDIA_PLAY_PAUSE,NativeKey.KEYCODE_BUTTON_B,NativeKey.KEYCODE_BUTTON_L1,NativeKey.KEYCODE_BUTTON_R1,NativeKey.KEYCODE_PAGE_UP,NativeKey.KEYCODE_PAGE_DOWN,NativeKey.KEYCODE_MEDIA_PREVIOUS,NativeKey.KEYCODE_MEDIA_NEXT,NativeKey.KEYCODE_MENU,NativeKey.KEYCODE_BUTTON_START))
        if(handles&&e.type==KeyEventType.KeyDown&&e.nativeKeyEvent.repeatCount==0)when(k){NativeKey.KEYCODE_F1->readQuestion();NativeKey.KEYCODE_F2->{speech.stop();readingQuestion=false};NativeKey.KEYCODE_F3,NativeKey.KEYCODE_F11->step(-1);NativeKey.KEYCODE_F4,NativeKey.KEYCODE_F10->step(1);in NativeKey.KEYCODE_F5..NativeKey.KEYCODE_F9->if(!confirm)choose(k-NativeKey.KEYCODE_F5);NativeKey.KEYCODE_F12->back();NativeKey.KEYCODE_VOICE_ASSIST->listenExam();NativeKey.KEYCODE_MEDIA_PLAY_PAUSE->readQuestion();NativeKey.KEYCODE_BUTTON_B->back();NativeKey.KEYCODE_BUTTON_L1,NativeKey.KEYCODE_PAGE_UP,NativeKey.KEYCODE_MEDIA_PREVIOUS->step(-1);NativeKey.KEYCODE_BUTTON_R1,NativeKey.KEYCODE_PAGE_DOWN,NativeKey.KEYCODE_MEDIA_NEXT->step(1);else->if(!result)confirm=true}
        handles
    }){
        val wide=maxWidth>=650.dp&&maxWidth>maxHeight
        val gold=Color(0xFFE9C17B);val ink=Color(0xFFF5E6D0);val muted=Color(0xFFBDAA90)
        Column(Modifier.fillMaxSize().padding(10.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                BookKey("Geri",Icons.Rounded.ArrowBack,Modifier.width(95.dp)){back()}
                Column(Modifier.weight(1f)){Text("HayBook • Sınav Merkezi",color=gold,fontSize=23.sp,fontWeight=FontWeight.Bold);Text(if(active)if(practice)"Konu çalışması" else "Süreli deneme" else "Soru bankası • denemeler • eğitim",color=muted,fontSize=11.sp)}
                if(active&&!practice&&!result)Text("%02d:%02d".format(left/60,left%60),color=gold,fontSize=22.sp,fontWeight=FontWeight.Bold)
                if(active&&!result){Column(Modifier.width(if(wide)148.dp else 105.dp),horizontalAlignment=Alignment.End){BookKey(if(voice.enabled) "Mikrofon açık" else "Mikrofon",if(voice.enabled)Icons.Rounded.Mic else Icons.Rounded.MicOff,Modifier.fillMaxWidth(),voice.enabled){listenExam()};Text(voice.status,color=if(voice.listening)Color(0xFF70E0AF)else muted,fontSize=10.sp,maxLines=2);if(voice.heard.isNotBlank())Text(voice.heard,color=muted,fontSize=9.sp,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)}}
            }
            if(error.isNotBlank())Text(error,color=Color(0xFFFFAA99),fontSize=12.sp)
            if(!active){
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberHayalScrollState("haybook_exam_hub_$group")),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    if(currentOwner)BookKey(if(learningDashboard)"Öğrenme panosunu kapat" else "Öğrenme panosu",Icons.Rounded.MenuBook,Modifier.fillMaxWidth(),learningDashboard){learningDashboard=!learningDashboard}
                    if(currentOwner&&learningDashboard)HayBookLearningDashboard(ctx)
                    if(currentOwner)BookKey(if(questionEditor)"Soru stüdyosunu kapat" else "Kendi testimi oluştur",Icons.Rounded.Edit,Modifier.fillMaxWidth(),questionEditor){questionEditor=!questionEditor}
                    if(currentOwner&&questionEditor)HayBookQuestionEditor(ctx,onChanged=::reloadBank)

                    BookPanel(Modifier.fillMaxWidth()){
                        Text("Soru bankası • "+visibleBank.size+" soru",color=gold,fontSize=18.sp,fontWeight=FontWeight.Bold)
                        val groups=visibleBank.map{it.group}.distinct()
                        groups.chunked(if(wide)4 else 2).forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){row.forEach{v->BookKey(v+" ("+visibleBank.count{it.group==v}+")",Icons.Rounded.MenuBook,Modifier.weight(1f),group==v){group=v;section="Tümü"}}}}
                        val selected=visibleBank.filter{it.group==group}
                        (listOf("Tümü")+selected.map{it.section}.distinct()).chunked(if(wide)4 else 2).forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){row.forEach{v->BookKey(v,Icons.Rounded.FilterList,Modifier.weight(1f),section==v){section=v}}}}
                        val filtered=selected.filter{section=="Tümü"||it.section==section}
                        BookKey(if(confidenceEnabled)"Cevap güveni: Açık" else "Cevap güveni: Kapalı",Icons.Rounded.CheckCircle,Modifier.fillMaxWidth(),confidenceEnabled){confidenceEnabled=!confidenceEnabled}
                        if(confidenceEnabled)Text("İsteğe bağlı öz değerlendirme; sınav puanını değiştirmez. Denemede sonuç sonda gösterilir.",color=muted,fontSize=11.sp)
                        BookKey("Konu çalış • "+filtered.size+" soru",Icons.Rounded.PlayArrow,Modifier.fillMaxWidth().focusRequester(first)){start(filtered,0,true)}
                        if(group=="Ehliyet"){val visual=selected.filter{it.scene.isNotBlank()||it.imageUrl.isNotBlank()||it.videoUrl.isNotBlank()};BookKey("Resimli ve animasyonlu sorular • "+visual.size,Icons.Rounded.OndemandVideo,Modifier.fillMaxWidth()){start(visual,0,true)}}
                        val missedCount=filtered.count{it.id in wrong}
                        val retry=remember(filtered,wrong,reviewLimit){HayExamReviewPolicy.missed(filtered,wrong,reviewLimit)}
                        BookPanel(Modifier.fillMaxWidth()){
                            Text("Eksik cevaplarım · $missedCount",color=gold,fontSize=15.sp,fontWeight=FontWeight.Bold)
                            Text("Seçili konu • Son çözümde yanlış veya boş kalan sorular",color=muted,fontSize=11.sp)
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                                listOf(10,20,5000).forEach{limit->BookKey(if(limit==5000)"Tümü" else "$limit soru",Icons.Rounded.FilterList,Modifier.weight(1f),reviewLimit==limit){reviewLimit=limit}}
                            }
                            if(retry.isNotEmpty())BookKey("Tekrar çöz · ${retry.size} soru",Icons.Rounded.Refresh,Modifier.fillMaxWidth()){start(retry,0,true)}
                            else Text("Bu konuda kayıtlı eksik cevap yok.",color=muted,fontSize=12.sp)
                        }
                        if(HayBookLeitnerStore.allowed(ctx,profile.name)){
                            BookPanel(Modifier.fillMaxWidth()){
                                Text("Aralıklı tekrar • 5 kutu",color=gold,fontSize=16.sp,fontWeight=FontWeight.Bold)
                                Text("Konu çalışması bittiğinde yalnız cevaplanan sorular planlanır. Doğru cevapta kutu ilerler; yanlışta ilk kutuya dönülür. Boş cevap ve süreli sınav planı değiştirmez.",color=muted,fontSize=11.sp)
                                BookKey(if(leitnerEnabled)"Tekrar planı açık" else "Tekrar planı kapalı",Icons.Rounded.CheckCircle,Modifier.fillMaxWidth(),leitnerEnabled,contentId="leitner_enable"){
                                    if(stillCurrent()){
                                        if(HayBookLeitnerStore.setEnabled(ctx,profile.name,!leitnerEnabled)){
                                            leitnerEnabled=!leitnerEnabled;leitnerSnapshot=HayBookLeitnerStore.read(ctx,profile.name);leitnerClock=System.currentTimeMillis();leitnerMessage=""
                                        }else error="Tekrar tercihi kaydedilemedi."
                                    }
                                }
                                if(leitnerEnabled){
                                    val due=remember(filtered,leitnerSnapshot,leitnerClock,profile,reviewLimit){HayBookLeitnerStore.due(filtered,leitnerSnapshot,profile.name,leitnerClock,reviewLimit.coerceAtMost(20)).filter{byId[it.id]==it}}
                                    if(leitnerSnapshot==null)Text("Tekrar kaydı okunamadı.",color=muted,fontSize=12.sp)
                                    else if(due.isEmpty())Text("Bu konuda zamanı gelmiş soru yok. Konu çalışması yaparak planı oluştur.",color=muted,fontSize=12.sp)
                                    else BookKey("Zamanı gelen soruları çöz • ${due.size}",Icons.Rounded.Refresh,Modifier.fillMaxWidth(),contentId="leitner_due"){
                                        if(stillCurrent()&&HayBookLeitnerStore.enabled(ctx,profile.name)){
                                            val fresh=HayBookLeitnerStore.read(ctx,profile.name)
                                            val ready=HayBookLeitnerStore.due(filtered,fresh,profile.name,System.currentTimeMillis(),reviewLimit.coerceAtMost(20)).filter{byId[it.id]==it}
                                            leitnerSnapshot=fresh
                                            if(ready.isNotEmpty())start(ready,0,true)else error="Şu anda tekrar edilecek soru bulunamadı."
                                        }
                                    }
                                    Text("Her turda en fazla 20 soru · Bu profil ve mevcut konu",color=muted,fontSize=10.sp)
                                }
                                if(leitnerSnapshot==null||leitnerSnapshot?.cards?.isNotEmpty()==true)
                                    BookKey("Bu profilin tekrar planını temizle",Icons.Rounded.Restore,Modifier.fillMaxWidth()){leitnerResetConfirm=true}
                            }
                        }
                        if(group=="Ehliyet"){BookPanel(Modifier.fillMaxWidth()){Text("GERÇEK SINAV DÜZENİNDE DENEME",color=gold,fontSize=18.sp,fontWeight=FontWeight.Bold);Text("50 soru • 45 dakika • 70 puan başarı sınırı",color=ink,fontSize=14.sp);Text("23 Trafik ve çevre · 12 İlk yardım · 9 Araç tekniği · 6 Trafik adabı",color=muted,fontSize=12.sp);Text("Sınav sırasında cevap açıklaması gösterilmez. Süre dolunca değerlendirilir. Alıştırma sorularıyla simülasyondur, resmî sınav değildir.",color=muted,fontSize=11.sp);BookKey("Sınavı başlat",Icons.Rounded.PlayArrow,Modifier.fillMaxWidth()){startDriving()}}}
                        Text("Deneme kitapları",color=gold,fontSize=15.sp,fontWeight=FontWeight.Bold)
                        selected.groupBy{it.exam}.entries.toList().chunked(if(wide)3 else 2).forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){row.forEach{(name,qs)->BookKey(name+" • "+qs.size,Icons.Rounded.Timer,Modifier.weight(1f)){start(qs,if(group=="Ehliyet")45 else 25,false)}}}}
                        Text("Ehliyet: ehliyet.digital çalışma soruları (MIT) ve HayBook özgün görsel soruları; MEB'in resmî sınavı değildir. Matematik: temel işlem alıştırmaları, YKS/LGS kapsamının tamamı değildir.",color=muted,fontSize=12.sp)
                    }
                    BookPanel(Modifier.fillMaxWidth()){
                        Text("Resmî ve ücretsiz eğitim kaynakları",color=gold,fontSize=17.sp,fontWeight=FontWeight.Bold)
                        BookKey("MEB • Ehliyet e-Sınav denemeleri",Icons.Rounded.OpenInNew,Modifier.fillMaxWidth()){examOpen(ctx,"https://esinavdeneme.meb.gov.tr/")}
                        BookKey("MEB • OGM soru bankası / YKS",Icons.Rounded.OpenInNew,Modifier.fillMaxWidth()){examOpen(ctx,"https://ogmmateryal.eba.gov.tr/soru-bankasi")}
                        BookKey("MEB • Ders kitapları ve denemeler",Icons.Rounded.OpenInNew,Modifier.fillMaxWidth()){examOpen(ctx,"https://ogmmateryal.eba.gov.tr/")}
                        BookKey("MEB • LGS ve yardımcı kaynaklar",Icons.Rounded.OpenInNew,Modifier.fillMaxWidth()){examOpen(ctx,"https://yardimcikaynaklar.meb.gov.tr/")}
                        if(currentOwner)BookKey(if(questionImportBusy)"Dosya inceleniyor…" else "Özel soru bankasını incele (JSON)",Icons.Rounded.FolderOpen,Modifier.fillMaxWidth()){if(!questionImportBusy)picker.launch(arrayOf("application/json","text/plain","application/octet-stream"))}
                        Text("JSON dizi biçimi: stem (soru), options (seçenekler), correct (0 tabanlı sıra), note (açıklama), imageUrl / videoUrl (HTTPS medya). Onaylanırsa yalnız eski içe aktarılan banka değiştirilir; kendi testlerin korunur.",color=muted,fontSize=11.sp)
                    }
                    HayDrivingResources(onPdf)
                    BookPanel(Modifier.fillMaxWidth()){Text("Son 10 ehliyet deneme sonucum",color=gold,fontSize=17.sp,fontWeight=FontWeight.Bold);Text(drivingResults.ifBlank{"Henüz süreli ehliyet denemesi tamamlanmadı."},color=ink,fontSize=12.sp)}
                    if(history.isNotBlank())BookPanel(Modifier.fillMaxWidth()){Text("Sonuç geçmişi",color=gold,fontSize=16.sp);Text(history,color=ink,fontSize=12.sp)}
                }
            }else if(q==null){Text("Soru bankası hazırlanıyor…",color=ink)}
            else{
                val questionPanel:@Composable ()->Unit={
                    BookPanel(Modifier.fillMaxWidth()){
                        if(result){val correct=questions.indices.count{answerList.getOrNull(it)==questions[it].correct};val blank=answerList.count{it<0};Text("Sonuç • "+(correct*100/questions.size)+" / 100",color=gold,fontSize=25.sp,fontWeight=FontWeight.Bold);Text("$correct doğru • "+(questions.size-correct-blank)+" yanlış • $blank boş",color=ink,fontSize=14.sp)
                            if(leitnerMessage.isNotBlank())Text(leitnerMessage,color=muted,fontSize=12.sp)
                            if(reviewIndices.isEmpty())Text("Tüm cevaplar doğru.",color=gold,fontSize=13.sp)
                            else {
                                Text("Yanlış ve boş cevaplar: "+reviewIndices.size,color=muted,fontSize=12.sp)
                                BookKey("Bu oturumun eksiklerini tekrar çöz",Icons.Rounded.Refresh,Modifier.fillMaxWidth()){
                                    val retry=reviewIndices.mapNotNull{questions.getOrNull(it)}
                                    start(retry,0,true)
                                }
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                                    BookKey("İlk yanlış / boş",Icons.Rounded.FilterList,Modifier.weight(1f)){index=reviewIndices.first()}
                                    BookKey("Sonraki yanlış / boş",Icons.Rounded.SkipNext,Modifier.weight(1f)){index=reviewIndices.firstOrNull{it>index}?:reviewIndices.first()}
                                }
                            }
                        }
                        if(sessionConfidence&&result){
                            Text("Güven değerlendirmesi",color=gold,fontSize=15.sp,fontWeight=FontWeight.Bold)
                            Text("Yalnız cevaplanan ve güven derecesi seçilen sorular. Puan değişmez.",color=muted,fontSize=11.sp)
                            if(confidenceSummary.isEmpty())Text("Derecelendirilmiş cevap yok.",color=muted,fontSize=12.sp)
                            confidenceSummary.forEach{summary->
                                Text("${listOf("","Emin değilim","Kısmen eminim","Eminim")[summary.level]} · ${summary.correct}/${summary.rated} doğru",color=ink,fontSize=12.sp)
                            }
                        }
                        if(result&&topicPages.isNotEmpty()){
                            val page=topicPage.coerceIn(0,topicPages.lastIndex)
                            val mixedGroups=topicMap.map{it.group}.distinct().size>1
                            Text("Konu haritası",color=gold,fontSize=17.sp,fontWeight=FontWeight.Bold)
                            Text("En çok eksik cevaplanan konular önce gösterilir.",color=muted,fontSize=11.sp)
                            topicPages[page].forEach{topic->
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
                                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                                        Text(if(mixedGroups)topic.group+" • "+topic.section else topic.section,color=ink,fontSize=14.sp,fontWeight=FontWeight.Medium,maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                        Text("${topic.correct} doğru • ${topic.wrong} yanlış • ${topic.blank} boş",color=muted,fontSize=11.sp)
                                        LinearProgressIndicator(progress={topic.correct.toFloat()/topic.total},modifier=Modifier.fillMaxWidth(),color=gold)
                                    }
                                    if(topic.missed.isNotEmpty())BookKey("İncele",Icons.Rounded.FilterList,Modifier.width(100.dp)){topic.nextMissed(index)?.let{index=it}}
                                }
                            }
                            if(topicPages.size>1){
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically){
                                    if(page>0)BookKey("Önceki",Icons.Rounded.SkipPrevious,Modifier.weight(1f)){topicPage=page-1}
                                    Text("${page+1} / ${topicPages.size}",color=muted,fontSize=12.sp,modifier=Modifier.weight(1f))
                                    if(page<topicPages.lastIndex)BookKey("Sonraki",Icons.Rounded.SkipNext,Modifier.weight(1f)){topicPage=page+1}
                                }
                            }
                        }
                        Text("Soru "+(index+1)+" / "+questions.size+" • "+q.section,color=gold,fontSize=13.sp,fontWeight=FontWeight.Bold)
                        LinearProgressIndicator(progress={(answerList.count{it>=0}.toFloat()/questions.size).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth(),color=gold)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){BookKey("Soruyu ve şıkları oku",Icons.Rounded.VolumeUp,Modifier.weight(1f)){readQuestion()};BookKey("Otomatik oku",Icons.Rounded.Headphones,Modifier.weight(1f),autoSpeak){autoSpeak=!autoSpeak}}
                        key(q.id){HayExamMedia(q,wide,onPlaying={mediaPlaying=it})}
                        Text(q.stem,color=ink,fontSize=if(wide)21.sp else 18.sp,fontWeight=FontWeight.Medium)
                        val selected=answerList.getOrNull(index)?:-1
                        if(!result&&!practice)Text("Cevaplanan: "+answerList.count{it>=0}+" • Boş: "+answerList.count{it<0}+" • İşaretli: "+flags.size,color=muted,fontSize=12.sp)
                        if(sessionConfidence&&!result&&(!practice||selected<0)&&confidence.size==questions.size){
                            Text("Cevabınızdan ne kadar eminsiniz? (İsteğe bağlı)",color=muted,fontSize=12.sp)
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                                listOf("Emin değilim","Kısmen","Eminim").forEachIndexed{i,label->
                                    val level=i+1
                                    BookKey(label,Icons.Rounded.CheckCircle,Modifier.weight(1f),confidence.getOrNull(index)==level){
                                        if(stillCurrent()&&index in confidence.indices&&!result&&(!practice||answerList.getOrNull(index)==-1)){
                                            confidence=confidence.toMutableList().also{it[index]=if(it[index]==level)0 else level}
                                        }
                                    }
                                }
                            }
                        }
                        q.options.forEachIndexed{i,opt->
                            val reveal=result||(practice&&selected>=0)
                            val prefix=if(reveal&&i==q.correct)"✓ " else if(reveal&&i==selected&&i!=q.correct)"✗ " else ""
                            BookKey(prefix+('A'+i)+") "+opt,Icons.Rounded.CheckCircle,Modifier.fillMaxWidth().then(if(i==0)Modifier.focusRequester(first)else Modifier),i==selected||(reveal&&i==q.correct)){choose(i)}
                        }
                        if(!result&&!practice&&selected>=0)BookKey("Cevabı temizle",Icons.Rounded.Close,Modifier.fillMaxWidth()){answerList=answerList.toMutableList().also{it[index]=-1}}
                        if(result||(practice&&selected>=0)){Text(if(selected==q.correct)"Doğru cevap!" else "Doğru seçenek: "+('A'+q.correct),color=gold,fontSize=14.sp);Text(q.note.ifBlank{"Kaynak açıklama vermiyor."},color=ink,fontSize=13.sp)}
                        Text(q.source,color=muted,fontSize=12.sp)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){BookKey("Önceki",Icons.Rounded.SkipPrevious,Modifier.weight(1f)){step(-1)};BookKey(if(index in flags)"İşaretli" else "İşaretle",Icons.Rounded.Bookmark,Modifier.weight(1f),index in flags){flags=if(index in flags)flags-index else flags+index};BookKey("Sonraki",Icons.Rounded.SkipNext,Modifier.weight(1f)){step(1)}}
                        if(result)BookKey("Sınav merkezine dön",Icons.Rounded.Home,Modifier.fillMaxWidth()){active=false;result=false}
                        else BookKey("Sınavı bitir",Icons.Rounded.Check,Modifier.fillMaxWidth()){confirm=true}
                    }
                }
                val navigator:@Composable ()->Unit={BookPanel(Modifier.fillMaxWidth()){Text("Soru haritası",color=gold,fontSize=16.sp,fontWeight=FontWeight.Bold);questions.indices.chunked(5).forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(3.dp)){row.forEach{i->BookKey((i+1).toString()+if(i in flags)"*" else "",if((answerList.getOrNull(i)?:-1)>=0)Icons.Rounded.Check else Icons.Rounded.Circle,Modifier.weight(1f),i==index){index=i}}}};Text("✓ cevaplandı • * işaretli",color=muted,fontSize=10.sp)}}
                if(wide)Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){Column(Modifier.weight(2f).fillMaxHeight().verticalScroll(rememberHayalScrollState("haybook_exam_q_${q.id}"))){questionPanel()};Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberHayalScrollState("haybook_exam_nav"))){navigator()}}
                else Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberHayalScrollState("haybook_exam_mobile_${q.id}")),verticalArrangement=Arrangement.spacedBy(8.dp)){questionPanel();navigator()}
            }
        }
    }
    }
    if(leitnerResetConfirm&&!active)AlertDialog(
        onDismissRequest={leitnerResetConfirm=false},
        title={HayalDialogFocusGuard("haybook_leitner_reset");Text("Tekrar planını temizle")},
        text={Text("Yalnız mevcut profilin aralıklı tekrar planı silinir. Deneme sonuçları ve yanlış-cevap geçmişi korunur.")},
        confirmButton={TextButton(onClick={
            if(stillCurrent()&&!active&&HayBookLeitnerStore.clear(ctx,profile.name)){leitnerSnapshot=HayBookLeitnerStore.read(ctx,profile.name);leitnerMessage=""}
            else error="Tekrar planı temizlenemedi."
            leitnerResetConfirm=false
        }){Text("Temizle")}},
        dismissButton={TextButton(onClick={leitnerResetConfirm=false}){Text("Vazgeç")}}
    )
    if(confirm)AlertDialog(
        onDismissRequest={confirm=false},
        title={
            HayalDialogFocusGuard("haybook_exam_finish")
            Text("Sınavı bitir")
        },
        text={
            CompositionLocalProvider(LocalFocusSection provides "haybook_exam_finish"){
                Text(if(prefs==null)"Cevapların değerlendirilecek; misafir sonuçları yalnız bu oturumda kalacak." else "Cevapların değerlendirilecek ve bu profilin sonucu kaydedilecek.")
            }
        },
        confirmButton={TextButton(onClick={finish()}){Text("Bitir")}},
        dismissButton={TextButton(onClick={confirm=false}){Text("Devam et")}}
    )
}
