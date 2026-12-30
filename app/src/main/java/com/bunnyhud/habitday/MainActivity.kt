package com.bunnyhud.habitday
import android.app.*
import android.content.*
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.animation.TranslateAnimation
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ClickableSpan
import android.text.method.LinkMovementMethod
import android.net.Uri
import android.app.DownloadManager
import android.media.MediaPlayer
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.os.Environment
import androidx.core.content.FileProvider
import java.io.File
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

data class Habit(val id:Long,val title:String,val start:Long,val end:Long,val hour:Int,val minute:Int,val completed:List<Long> = emptyList())
data class MiniNote(val id:Long,val title:String,val body:String,val updated:Long)
class MainActivity:AppCompatActivity(){
 private val prefs by lazy{getSharedPreferences("habits",MODE_PRIVATE)}
 private val items=mutableListOf<Habit>()
 private val notes=mutableListOf<MiniNote>()
 private var searchQuery=""
 private var goalFilter="all"
 private lateinit var list:LinearLayout
 private val fmt=SimpleDateFormat("dd.MM.yyyy",Locale.getDefault())
 private val blue=Color.rgb(0,122,255)
 private var ambientPlayer:MediaPlayer?=null
 private var playingTrack:String?=null
 private val darkMode get()=prefs.getBoolean("dark_mode",false)
 private val glassMode get()=prefs.getBoolean("liquid_glass",false)
 private fun themed(light:Int,dark:Int)=if(darkMode)dark else light
 private fun resolveTextColor(color:Int):Int {
  if(color==blue || !darkMode) return color
  val r=Color.red(color);val g=Color.green(color);val b=Color.blue(color)
  val luminance=(r*299+g*587+b*114)/1000
  return if(luminance<92) 0xFFEAF1FA.toInt() else color
 }
 private fun surfaceDrawable(color:Int,radius:Int):GradientDrawable {
  val r=Color.red(color);val g=Color.green(color);val b=Color.blue(color)
  val neutral=(kotlin.math.max(r,kotlin.math.max(g,b))-kotlin.math.min(r,kotlin.math.min(g,b))<42 && (r+g+b)/3>175)
  val base=if(neutral && darkMode) 0xFF202C3C.toInt() else color
  val drawable=GradientDrawable()
  drawable.cornerRadius=dp(radius).toFloat()
  if(glassMode) {
   val top=if(darkMode) 0xCC344A66.toInt() else 0xDDFBFDFF.toInt()
   val bottom=if(darkMode) 0xAA18283D.toInt() else 0xBBD8E9FA.toInt()
   drawable.orientation=GradientDrawable.Orientation.TOP_BOTTOM
   drawable.colors=intArrayOf(top,bottom)
   drawable.setStroke(dp(1),if(darkMode)0x99B9D8FA.toInt() else 0xCCFFFFFF.toInt())
  } else {
   drawable.setColor(base)
   if(neutral && darkMode) drawable.setStroke(dp(1),0xFF34445A.toInt())
  }
  return drawable
 }
 private fun animateThemeToggle(button:View) {
  button.isEnabled=false
  button.animate().rotationBy(180f).scaleX(0.72f).scaleY(0.72f).alpha(0.45f).setDuration(180).withEndAction {
   prefs.edit().putBoolean("dark_mode",!darkMode).apply()
   androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(if(darkMode) androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES else androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO)
   overridePendingTransition(android.R.anim.fade_in,android.R.anim.fade_out)
  }.start()
 }
 private fun applyTheme(){
  window.decorView.setBackgroundColor(themed(0xFFF4F7FC.toInt(),0xFF101722.toInt()))
  findViewById<View>(android.R.id.content)?.setBackgroundColor(themed(0xFFF4F7FC.toInt(),0xFF101722.toInt()))
  findViewById<TextView>(R.id.themeButton).text=if(darkMode)"☀" else "☾"
  findViewById<TextView>(R.id.themeButton).setTextColor(blue)
  findViewById<TextView>(R.id.liquidButton).apply { text=if(glassMode) "Liquid Bounce ✓" else "Liquid Bounce"; setTextColor(blue); background=surfaceDrawable(0xFFFFFFFF.toInt(),16) }
  findViewById<TextView>(R.id.addButton).background=if(glassMode) surfaceDrawable(blue,18) else getDrawable(R.drawable.button_bg)
  findViewById<TextView>(R.id.testNotificationButton).background=if(glassMode) surfaceDrawable(0xFFFFFFFF.toInt(),16) else getDrawable(R.drawable.card_bg)
  findViewById<TextView>(R.id.menuButton).background=surfaceDrawable(0xFFFFFFFF.toInt(),16)
  findViewById<TextView>(R.id.themeButton).background=surfaceDrawable(0xFFFFFFFF.toInt(),16)
  findViewById<TextView>(R.id.subtitle).setTextColor(themed(0xFF7C899B.toInt(),0xFF9BAAC0.toInt()))
  list.setBackgroundColor(Color.TRANSPARENT)
  findViewById<View>(R.id.addButton).elevation=dp(if(glassMode)8 else 3).toFloat()
  findViewById<View>(R.id.testNotificationButton).elevation=dp(if(glassMode)7 else 1).toFloat()
  findViewById<View>(R.id.menuButton).elevation=dp(if(glassMode)8 else 2).toFloat()
  findViewById<View>(R.id.themeButton).elevation=dp(if(glassMode)8 else 2).toFloat()
  findViewById<View>(R.id.liquidButton).elevation=dp(if(glassMode)8 else 2).toFloat()
 }
 override fun onCreate(savedInstanceState:Bundle?){androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(if(getSharedPreferences("habits",MODE_PRIVATE).getBoolean("dark_mode",false)) androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES else androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO);super.onCreate(savedInstanceState);setContentView(R.layout.activity_main);list=findViewById(R.id.list);load();loadNotes()
  findViewById<View>(R.id.filterGoalsButton).setOnClickListener{view->
   val popup=PopupMenu(this,view)
   popup.menu.add(0,0,0,"Все цели")
   popup.menu.add(0,1,1,"Активные")
   popup.menu.add(0,2,2,"Завершённые")
   popup.setOnMenuItemClickListener{item->
    goalFilter=when(item.itemId){1->"active";2->"finished";else->"all"}
    (view as TextView).text=when(goalFilter){"active"->"Активные ▾";"finished"->"Завершённые ▾";else->"Все ▾"}
    render()
    true
   }
   popup.show()
  }
  findViewById<EditText>(R.id.searchGoals).addTextChangedListener(object:android.text.TextWatcher{
   override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
   override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){searchQuery=s?.toString()?.trim().orEmpty();render()}
   override fun afterTextChanged(s:android.text.Editable?){}
  })
  findViewById<View>(R.id.infoButton).setOnClickListener{showAbout()}
  findViewById<View>(R.id.themeButton).setOnClickListener{animateThemeToggle(it)}
  findViewById<View>(R.id.liquidButton).setOnClickListener{val v=it;v.animate().scaleX(0.94f).scaleY(0.94f).alpha(0.55f).setDuration(100).withEndAction{prefs.edit().putBoolean("liquid_glass",!glassMode).apply();recreate();overridePendingTransition(android.R.anim.fade_in,android.R.anim.fade_out)}.start()}
  findViewById<View>(R.id.menuButton).setOnClickListener{showNotesDrawer()}
  findViewById<View>(R.id.addButton).setOnClickListener{edit(null)}
  findViewById<View>(R.id.testNotificationButton).setOnClickListener{testNotification()}
  if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=0)requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),4)
  applyTheme()
  applySavedWallpaper()
  render()
  checkForUpdates()
 }
 override fun onResume(){super.onResume();if(::list.isInitialized)items.filter{it.end>=System.currentTimeMillis()}.forEach{schedule(it)};if(::list.isInitialized)checkDownloadedUpdate()}
 override fun onDestroy(){stopAmbient();super.onDestroy()}
 @Suppress("DEPRECATION")
 private fun checkForUpdates(){
  val packageInfo=packageManager.getPackageInfo(packageName,0)
  val code=if(android.os.Build.VERSION.SDK_INT>=28)packageInfo.longVersionCode.toInt() else packageInfo.versionCode
  UpdateHelper.check(this,code){info->
   if(info==null||isFinishing)return@check
   val later=prefs.getLong("update_later_until",0L)
   if(System.currentTimeMillis()<later)return@check
   showUpdateDialog(info)
  }
 }
 private fun showUpdateDialog(info:UpdateInfo){
  val d=Dialog(this)
  val panel=LinearLayout(this).apply{orientation=1;gravity=Gravity.CENTER_HORIZONTAL;setPadding(dp(26),dp(34),dp(26),dp(26));background=rounded(0xFF101D35.toInt(),0)}
  panel.addView(txt("✦  НОВАЯ ВЕРСИЯ",13,true,0xFF76B7FF.toInt()).apply{gravity=Gravity.CENTER})
  panel.addView(txt("Доступно обновление!",27,true,Color.WHITE).apply{gravity=Gravity.CENTER;setPadding(0,dp(22),0,dp(8))})
  panel.addView(txt("Версия ${info.versionName}",19,true,0xFF76B7FF.toInt()).apply{gravity=Gravity.CENTER})
  panel.addView(txt(info.notes,15,false,0xFFD5DFEF.toInt()).apply{gravity=Gravity.CENTER;textAlignment=View.TEXT_ALIGNMENT_CENTER;setPadding(0,dp(18),0,dp(24))})
  val update=actionChip("Обновить сейчас",false){d.dismiss();startUpdateDownload(info)}.apply{setTextColor(Color.WHITE);background=rounded(0xFF007AFF.toInt(),16);textSize=15f;setPadding(dp(22),dp(15),dp(22),dp(15))}
  panel.addView(update,LinearLayout.LayoutParams(-1,-2))
  panel.addView(actionChip("Позже",false){prefs.edit().putLong("update_later_until",System.currentTimeMillis()+24*60*60*1000L).apply();d.dismiss()}.apply{setTextColor(0xFFB6C7DC.toInt());background=rounded(0xFF1D3152.toInt(),16);gravity=Gravity.CENTER;setPadding(dp(18),dp(13),dp(18),dp(13))},LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)})
  d.setContentView(panel);d.setCancelable(false);d.show();d.window?.let{w->w.setBackgroundDrawableResource(android.R.color.transparent);w.setLayout(android.view.WindowManager.LayoutParams.MATCH_PARENT,android.view.WindowManager.LayoutParams.MATCH_PARENT);w.setGravity(Gravity.CENTER);w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(0.78f);w.statusBarColor=0xFF101D35.toInt();w.navigationBarColor=0xFF101D35.toInt()}
 }
 private fun startUpdateDownload(info:UpdateInfo){
  try{val id=UpdateHelper.download(this,info);Toast.makeText(this,"Загрузка обновления началась. Прогресс будет в уведомлениях.",Toast.LENGTH_LONG).show()}
  catch(e:Exception){Toast.makeText(this,"Не удалось начать загрузку. Проверь интернет.",Toast.LENGTH_LONG).show()}
 }
 private fun checkDownloadedUpdate(){
  val id=prefs.getLong("update_download_id",-1L);if(id<0)return
  val q=DownloadManager.Query().setFilterById(id)
  val cursor=(getSystemService(DOWNLOAD_SERVICE) as DownloadManager).query(q)?:return
  cursor.use{
   if(!it.moveToFirst())return
   val status=it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
   if(status==DownloadManager.STATUS_SUCCESSFUL){prefs.edit().remove("update_download_id").apply();showInstallReady()}
   else if(status==DownloadManager.STATUS_FAILED){prefs.edit().remove("update_download_id").apply();Toast.makeText(this,"Загрузка обновления не удалась. Попробуй позже.",Toast.LENGTH_LONG).show()}
  }
 }
 private fun showInstallReady(){
  val d=Dialog(this);val panel=LinearLayout(this).apply{orientation=1;setPadding(dp(22),dp(24),dp(22),dp(20));background=rounded(Color.WHITE,24)}
  panel.addView(txt("Обновление загружено",21,true,0xFF17243A.toInt()))
  panel.addView(txt("Файл готов. Android попросит подтвердить установку.",14,false,0xFF8190A3.toInt()).apply{setPadding(0,dp(8),0,dp(16))})
  panel.addView(actionChip("Установить",false){d.dismiss();installDownloadedApk()}.apply{gravity=Gravity.CENTER;setTextColor(Color.WHITE);background=rounded(blue,14);setPadding(dp(22),dp(13),dp(22),dp(13))})
  panel.addView(actionChip("Позже",false){d.dismiss()}.apply{gravity=Gravity.CENTER})
  d.setContentView(panel);d.show();styleDialog(d)
 }
 private fun installDownloadedApk(){
  if(android.os.Build.VERSION.SDK_INT>=26&&!packageManager.canRequestPackageInstalls()){
   startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:$packageName")));Toast.makeText(this,"Разреши установку обновлений и вернись в приложение.",Toast.LENGTH_LONG).show();return
  }
  val file=File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),"habit-day-update.apk")
  if(!file.exists()){Toast.makeText(this,"Файл обновления не найден. Скачай его ещё раз.",Toast.LENGTH_LONG).show();return}
  val uri=FileProvider.getUriForFile(this,packageName+".provider",file)
  val intent=Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
  startActivity(intent)
 }
 private fun load(){items.clear();val a=JSONArray(prefs.getString("items","[]"));for(i in 0 until a.length()){val o=a.getJSONObject(i);val done=o.optJSONArray("completed")?:JSONArray();val days=mutableListOf<Long>();for(j in 0 until done.length())days.add(done.optLong(j));items.add(Habit(o.getLong("id"),o.getString("title"),o.getLong("start"),o.getLong("end"),o.optInt("hour",9),o.optInt("minute",0),days))}}
 private fun save(){val a=JSONArray();items.forEach{h->a.put(JSONObject().put("id",h.id).put("title",h.title).put("start",h.start).put("end",h.end).put("hour",h.hour).put("minute",h.minute).put("completed",JSONArray(h.completed)))};prefs.edit().putString("items",a.toString()).apply();GoalWidgetProvider.refresh(this)}
 private fun loadNotes(){notes.clear();val a=JSONArray(prefs.getString("notes","[]"));for(i in 0 until a.length()){val o=a.getJSONObject(i);notes.add(MiniNote(o.getLong("id"),o.optString("title","Заметка"),o.optString("body",""),o.optLong("updated",0)))}}
 private fun saveNotes(){val a=JSONArray();notes.forEach{n->a.put(JSONObject().put("id",n.id).put("title",n.title).put("body",n.body).put("updated",n.updated))};prefs.edit().putString("notes",a.toString()).apply()}
 private fun render(){
  list.removeAllViews()
  findViewById<View>(R.id.empty).visibility=if(items.isEmpty())View.VISIBLE else View.GONE
  val nowForFilter=System.currentTimeMillis()
  val filtered=items.filter{habit->
   habit.title.contains(searchQuery,true) && when(goalFilter){
    "active"->habit.end>=nowForFilter
    "finished"->habit.end<nowForFilter
    else->true
   }
  }.sortedByDescending{it.id}
  if(items.isNotEmpty()&&filtered.isEmpty()){
   list.addView(txt("Ничего не найдено",14,false,themed(0xFF8190A3.toInt(),0xFFB7C4D5.toInt())).apply{gravity=Gravity.CENTER;setPadding(0,dp(28),0,dp(28))})
  }
  filtered.forEach{h->
  val card=LinearLayout(this).apply{orientation=1;setPadding(dp(18),dp(18),dp(18),dp(16));background=rounded(themed(0xFFFFFFFF.toInt(),0xFF1B2736.toInt()),24);elevation=dp(3).toFloat()}
  val now=System.currentTimeMillis()
  val day=((now-h.start).coerceAtLeast(0)/86400000L)+1
  val left=((h.end-now).coerceAtLeast(0)/86400000L)
  val pct=(((now-h.start).coerceAtLeast(0).toDouble()/(h.end-h.start).coerceAtLeast(1))*100).toInt().coerceIn(0,100)
  val heading=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL}
  heading.addView(txt(h.title,18,true,themed(0xFF202633.toInt(),0xFFF0F4FA.toInt())),LinearLayout.LayoutParams(0,-2,1f))
  val badge=txt("ДЕНЬ $day",10,true,blue).apply{background=pill(0xFFE7F2FF.toInt());setPadding(dp(10),dp(7),dp(10),dp(7))}
  heading.addView(badge)
  card.addView(heading)
  card.addView(txt("Осталось $left дн.  ·  $pct% пройдено",13,false,themed(0xFF718096.toInt(),0xFFAFBBCB.toInt())).apply{setPadding(0,dp(12),0,dp(10))})
  val progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;progress=pct;progressTintList=android.content.res.ColorStateList.valueOf(blue);progressBackgroundTintList=android.content.res.ColorStateList.valueOf(if(darkMode)0xFF34445A.toInt() else 0xFFE7EDF5.toInt())}
  card.addView(progress,LinearLayout.LayoutParams(-1,dp(8)))
  card.addView(txt(fmt.format(Date(h.start))+"  —  "+fmt.format(Date(h.end))+"   •   "+String.format(Locale.getDefault(),"%02d:%02d",h.hour,h.minute),11,false,themed(0xFF8994A5.toInt(),0xFF9BAAC0.toInt())).apply{setPadding(0,dp(10),0,dp(14))})
  val row=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL;orientation=0}
  val today=Calendar.getInstance().apply{set(Calendar.HOUR_OF_DAY,0);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)}.timeInMillis
  val marked=h.completed.contains(today)
  val mark=actionChip(if(marked)"✓ Отмечено" else "✓ Отметить сегодня",false){
   val updated=if(marked)h.copy(completed=h.completed.filter{it!=today}) else h.copy(completed=h.completed+today)
   val index=items.indexOfFirst{it.id==h.id};if(index>=0)items[index]=updated
   save();render()
  }.apply{
   textSize=12f
   setTextColor(if(marked)Color.WHITE else blue)
   background=if(marked)rounded(0xFF168B68.toInt(),15) else rounded(if(darkMode)0xFF263B55.toInt() else 0xFFEAF3FF.toInt(),15)
   layoutParams=LinearLayout.LayoutParams(0,dp(48),1f).apply{rightMargin=dp(8)}
  }
  val editButton=actionChip("✎",false){edit(h)}.apply{
   textSize=20f
   background=rounded(if(darkMode)0xFF263B55.toInt() else 0xFFEAF3FF.toInt(),15)
   contentDescription="Изменить цель"
   layoutParams=LinearLayout.LayoutParams(dp(50),dp(48)).apply{rightMargin=dp(8)}
  }
  val deleteButton=actionChip("▤",true){items.removeAll{it.id==h.id};cancel(h.id);save();render()}.apply{
   text="⌫"
   textSize=23f
   setTextColor(0xFFD94A55.toInt())
   background=rounded(if(darkMode)0xFF482B36.toInt() else 0xFFFFE9EC.toInt(),15)
   contentDescription="Удалить цель"
   layoutParams=LinearLayout.LayoutParams(dp(50),dp(48))
  }
  row.addView(mark);row.addView(editButton);row.addView(deleteButton)
  card.addView(row)
  list.addView(card,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(14)})
 }}
 private fun showAbout(){
  val d=Dialog(this);val panel=LinearLayout(this).apply{orientation=1;setPadding(dp(22),dp(20),dp(22),dp(18));background=rounded(0xFFFFFFFF.toInt(),24)}
  panel.addView(txt("О приложении",21,true,0xFF17243A.toInt()))
  val message=TextView(this).apply{textSize=15f;setTextColor(resolveTextColor(0xFF273449.toInt()));setPadding(0,dp(14),0,dp(12));movementMethod=LinkMovementMethod.getInstance()}
  val s=SpannableString("Создатель: @K1SW7\nРазработка: ChatGPT\nИдея и направление проекта: @K1SW7\nСделано на Kotlin для Android ✨\n\nМаленькие шаги — большие перемены.")
  fun link(label:String,url:String){val start=s.indexOf(label);if(start>=0)s.setSpan(object:ClickableSpan(){override fun onClick(widget:View){startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))};override fun updateDrawState(ds:android.text.TextPaint){ds.color=blue;ds.isUnderlineText=false;ds.isFakeBoldText=true}},start,start+label.length,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)}
  link("@K1SW7","https://t.me/K1SW7");link("ChatGPT","https://chatgpt.com");message.text=s;panel.addView(message)
  val row=LinearLayout(this).apply{gravity=Gravity.END;addView(actionChip("Понятно",false){d.dismiss()})};panel.addView(row)
  d.setContentView(panel);d.show();styleDialog(d)
 }
 private fun testNotification(){
  if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=0){requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),5);Toast.makeText(this,"Разреши уведомления и нажми тест ещё раз",Toast.LENGTH_LONG).show();return}
  val id=System.currentTimeMillis()
  val i=Intent(this,ReminderReceiver::class.java).putExtra("id",id).putExtra("title","Тест уведомления").putExtra("start",System.currentTimeMillis()).putExtra("end",System.currentTimeMillis()+86400000L).putExtra("test",true)
  val p=PendingIntent.getBroadcast(this,id.toInt(),i,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val a=getSystemService(ALARM_SERVICE) as AlarmManager
  a.set(AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+3500L,p)
  Toast.makeText(this,"Тестовое уведомление придёт примерно через 3 секунды",Toast.LENGTH_LONG).show()
 }

 private fun todayKey():String=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date())
 private fun waterAmount():Int=prefs.getInt("water_${todayKey()}",0)
 private fun showWaterTracker(){
  val d=Dialog(this)
  val panel=LinearLayout(this).apply{orientation=1;setPadding(dp(22),dp(20),dp(22),dp(18));background=rounded(themed(Color.WHITE,0xFF1B2736.toInt()),24)}
  panel.addView(txt("💧 Трекер воды",22,true,themed(0xFF17243A.toInt(),0xFFF0F4FA.toInt())))
  val goal=prefs.getInt("water_goal",2000);val amount=waterAmount()
  val value=txt("$amount мл",32,true,0xFF168BD2.toInt()).apply{gravity=Gravity.CENTER;setPadding(0,dp(16),0,dp(4))}
  val sub=txt("Цель: $goal мл",13,false,themed(0xFF718096.toInt(),0xFFB7C4D5.toInt())).apply{gravity=Gravity.CENTER}
  val progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=goal;this.progress=amount.coerceAtMost(goal);progressTintList=android.content.res.ColorStateList.valueOf(0xFF35A9E8.toInt())}
  panel.addView(value);panel.addView(sub);panel.addView(progress,LinearLayout.LayoutParams(-1,dp(10)).apply{topMargin=dp(14);bottomMargin=dp(16)})
  val buttons=LinearLayout(this).apply{gravity=Gravity.CENTER}
  listOf(150,250,350,500).forEach{ml->buttons.addView(actionChip("+$ml мл",false){val next=waterAmount()+ml;prefs.edit().putInt("water_${todayKey()}",next).apply();d.dismiss();showWaterTracker()})}
  panel.addView(buttons)
  panel.addView(actionChip("Изменить дневную цель",false){val input=EditText(this).apply{inputType=android.text.InputType.TYPE_CLASS_NUMBER;setText(goal.toString());hint="Цель в мл"};android.app.AlertDialog.Builder(this).setTitle("Дневная цель").setView(input).setNegativeButton("Отмена",null).setPositiveButton("Сохранить"){_,_->val g=input.text.toString().toIntOrNull()?.coerceIn(250,10000)?:goal;prefs.edit().putInt("water_goal",g).apply();d.dismiss();showWaterTracker()}.show()}.apply{layoutParams=LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(12)}})
  panel.addView(actionChip("Сбросить сегодняшний счётчик",true){prefs.edit().remove("water_${todayKey()}").apply();d.dismiss();showWaterTracker()})
  panel.addView(actionChip("Готово",false){d.dismiss()})
  d.setContentView(panel);d.show();styleDialog(d)
 }
 private fun showStopwatch(){
  val d=Dialog(this);var started=0L;var elapsed=0L;var running=false
  val panel=LinearLayout(this).apply{orientation=1;gravity=Gravity.CENTER_HORIZONTAL;setPadding(dp(22),dp(24),dp(22),dp(20));background=rounded(themed(Color.WHITE,0xFF1B2736.toInt()),24)}
  panel.addView(txt("⏱ Секундомер",22,true,themed(0xFF17243A.toInt(),0xFFF0F4FA.toInt())))
  val clock=txt("00:00.00",36,true,blue).apply{gravity=Gravity.CENTER;setPadding(0,dp(28),0,dp(24))}
  panel.addView(clock)
  val handler=android.os.Handler(mainLooper)
  val tick=object:Runnable{override fun run(){if(!d.isShowing)return;if(running){val total=elapsed+System.currentTimeMillis()-started;val ms=total%1000/10;val sec=total/1000%60;val min=total/60000;clock.text=String.format(Locale.getDefault(),"%02d:%02d.%02d",min,sec,ms);handler.postDelayed(this,30)}}}
  val row=LinearLayout(this).apply{gravity=Gravity.CENTER}
  row.addView(actionChip("Старт",false){if(!running){started=System.currentTimeMillis();running=true;handler.post(tick)}})
  row.addView(actionChip("Пауза",false){if(running){elapsed+=System.currentTimeMillis()-started;running=false;handler.removeCallbacks(tick)}})
  row.addView(actionChip("Сброс",true){running=false;elapsed=0;started=0;handler.removeCallbacks(tick);clock.text="00:00.00"})
  panel.addView(row);panel.addView(actionChip("Закрыть",false){d.dismiss()})
  d.setOnDismissListener{handler.removeCallbacks(tick)}
  d.setContentView(panel);d.show();styleDialog(d)
 }
 private fun showAlarm(){
  val cal=Calendar.getInstance()
  TimePickerDialog(this,{_,hour,minute->
   cal.set(Calendar.HOUR_OF_DAY,hour);cal.set(Calendar.MINUTE,minute);cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0)
   if(cal.timeInMillis<=System.currentTimeMillis())cal.add(Calendar.DAY_OF_YEAR,1)
   val id=System.currentTimeMillis()
   val intent=Intent(this,DailyAlarmReceiver::class.java).putExtra("id",id).putExtra("hour",hour).putExtra("minute",minute)
   val pending=PendingIntent.getBroadcast(this,id.toInt(),intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
   val alarm=getSystemService(ALARM_SERVICE) as AlarmManager
   if(android.os.Build.VERSION.SDK_INT>=31&&!alarm.canScheduleExactAlarms())alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,cal.timeInMillis,pending) else alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,cal.timeInMillis,pending)
   Toast.makeText(this,"Будильник установлен на %02d:%02d".format(hour,minute),Toast.LENGTH_LONG).show()
  },cal.get(Calendar.HOUR_OF_DAY),cal.get(Calendar.MINUTE),true).show()
 }
 private fun showNotesDrawer(){
  lateinit var popup:PopupWindow
  val panel=LinearLayout(this).apply{orientation=1;setPadding(dp(18),dp(20),dp(18),dp(14));background=surfaceDrawable(Color.WHITE,0)}
  val head=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
  head.addView(txt("Мои заметки",20,true,0xFF17243A.toInt()),LinearLayout.LayoutParams(0,-2,1f))
  head.addView(actionChip("＋",false){editNote(null);})
  panel.addView(head)
  panel.addView(txt("Короткие мысли и напоминания",12,false,0xFF8995A6.toInt()).apply{setPadding(0,dp(5),0,dp(14))})
  val toolsRow=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL}
  toolsRow.addView(actionChip("📊 Статистика",false){showStatsDialog()})
  toolsRow.addView(actionChip("▦ Календарь",false){showCalendarDialog()})
  toolsRow.addView(actionChip("☀ Итоги дня",false){showDailySummary()})
  panel.addView(toolsRow)
  val dailyTools=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL}
  dailyTools.addView(actionChip("💧 Вода",false){showWaterTracker()})
  dailyTools.addView(actionChip("⏱ Секундомер",false){showStopwatch()})
  dailyTools.addView(actionChip("⏰ Будильник",false){showAlarm()})
  panel.addView(dailyTools.apply{setPadding(0,dp(8),0,dp(8))})
  val libraryRow=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL}
  libraryRow.addView(actionChip("🎧 Звуки",false){showSoundLibrary()})
  libraryRow.addView(actionChip("✦ Планы",false){showPlanLibrary()})
  libraryRow.addView(actionChip("🎨 Обои",false){showWallpaperLibrary()})
  panel.addView(libraryRow.apply{setPadding(0,dp(4),0,dp(8))})
  val backupRow=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL}
  backupRow.addView(actionChip("Экспорт копии",false){copyBackup()})
  backupRow.addView(actionChip("Поделиться копией",false){shareBackup()})
  backupRow.addView(actionChip("Импорт копии",false){importBackup()})
  panel.addView(backupRow.apply{setPadding(0,dp(4),0,dp(12))})
  val scroll=ScrollView(this);val content=LinearLayout(this).apply{orientation=1};scroll.addView(content);panel.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  if(notes.isEmpty())content.addView(txt("Здесь пока пусто.\nНажми «+», чтобы создать заметку.",14,false,0xFF8A96A7.toInt()).apply{gravity=Gravity.CENTER;textAlignment=View.TEXT_ALIGNMENT_CENTER;setPadding(dp(12),dp(35),dp(12),dp(35))})
  notes.sortedByDescending{it.updated}.forEach{n->
   val card=LinearLayout(this).apply{orientation=1;setPadding(dp(13),dp(12),dp(13),dp(10));background=pill(0xFFF1F6FC.toInt())}
   card.addView(txt(n.title,15,true,0xFF243247.toInt()))
   card.addView(txt(n.body,12,false,0xFF718096.toInt()).apply{maxLines=3;setPadding(0,dp(5),0,dp(6))})
   val actions=LinearLayout(this).apply{gravity=Gravity.END}
   actions.addView(actionChip("Открыть",false){editNote(n)})
   actions.addView(actionChip("Удалить",true){notes.removeAll{it.id==n.id};saveNotes();popup.dismiss();showNotesDrawer()})
   card.addView(actions);content.addView(card,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(10)})
  }
  popup=PopupWindow(panel,dp(310),-1,true).apply{elevation=dp(18).toFloat();setBackgroundDrawable(surfaceDrawable(Color.WHITE,0));isOutsideTouchable=true;animationStyle=android.R.style.Animation_Activity}
  popup.showAtLocation(findViewById(android.R.id.content),Gravity.END or Gravity.TOP,0,0)
  panel.startAnimation(TranslateAnimation(dp(310).toFloat(),0f,0f,0f).apply{duration=220;fillAfter=true})
 }
 private fun editNote(old:MiniNote?){
  val dialog=Dialog(this)
  val panel=LinearLayout(this).apply{orientation=1;setPadding(dp(22),dp(20),dp(22),dp(18));background=rounded(0xFFFFFFFF.toInt(),24)}
  panel.addView(txt(if(old==null)"Новая заметка" else "Изменить заметку",21,true,0xFF17243A.toInt()))
  panel.addView(txt("Сохрани важную мысль — она останется на телефоне.",13,false,0xFF8190A3.toInt()).apply{setPadding(0,dp(5),0,dp(14))})
  val title=EditText(this).apply{hint="Название заметки";setText(old?.title?:"");textSize=16f;setSingleLine(true);background=rounded(0xFFF2F6FC.toInt(),14);setTextColor(resolveTextColor(0xFF243247.toInt()));setHintTextColor(themed(0xFF8995A6.toInt(),0xFF9BAAC0.toInt()));setPadding(dp(14),dp(12),dp(14),dp(12))}
  val body=EditText(this).apply{hint="Напиши здесь свою заметку…";setText(old?.body?:"");textSize=15f;minLines=4;gravity=Gravity.TOP;background=rounded(0xFFF2F6FC.toInt(),14);setTextColor(resolveTextColor(0xFF243247.toInt()));setHintTextColor(themed(0xFF8995A6.toInt(),0xFF9BAAC0.toInt()));setPadding(dp(14),dp(12),dp(14),dp(12))}
  panel.addView(title);panel.addView(body,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(10)})
  val footer=LinearLayout(this).apply{gravity=Gravity.END;setPadding(0,dp(16),0,0)}
  footer.addView(actionChip("Отмена",false){dialog.dismiss()})
  footer.addView(actionChip("Сохранить",false){val t=title.text.toString().trim();val b=body.text.toString().trim();if(t.isEmpty()&&b.isEmpty()){title.error="Напиши хотя бы что-нибудь";return@actionChip};val n=MiniNote(old?.id?:System.currentTimeMillis(),t.ifEmpty{"Без названия"},b,System.currentTimeMillis());if(old!=null)notes.removeAll{it.id==old.id};notes.add(n);saveNotes();dialog.dismiss();Toast.makeText(this,"Заметка сохранена",Toast.LENGTH_SHORT).show()})
  panel.addView(footer);dialog.setContentView(panel);styleDialog(dialog);dialog.show();styleDialog(dialog)
 }

 private fun showDailySummary(){
  val today=Calendar.getInstance().apply{
   set(Calendar.HOUR_OF_DAY,0);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)
  }.timeInMillis
  val active=items.filter{it.end>=today}
  val completed=active.count{it.completed.contains(today)}
  val totalMarks=items.sumOf{it.completed.distinct().size}
  val rate=if(active.isEmpty())0 else (completed*100/active.size)
  val d=Dialog(this)
  val panel=LinearLayout(this).apply{
   orientation=1
   setPadding(dp(22),dp(22),dp(22),dp(18))
   background=rounded(themed(Color.WHITE,0xFF1B2736.toInt()),24)
  }
  panel.addView(txt("Итоги дня",22,true,themed(0xFF17243A.toInt(),0xFFF0F4FA.toInt())))
  panel.addView(txt(SimpleDateFormat("EEEE, d MMMM",Locale("ru")).format(Date(today)).replaceFirstChar{it.uppercase()},13,false,0xFF8190A3.toInt()).apply{setPadding(0,dp(5),0,dp(16))})
  panel.addView(txt("$completed из ${active.size}",34,true,blue).apply{gravity=Gravity.CENTER})
  panel.addView(txt("Целей отмечено сегодня · $rate%",14,false,themed(0xFF64748B.toInt(),0xFFB7C4D5.toInt())).apply{gravity=Gravity.CENTER;setPadding(0,dp(4),0,dp(18))})
  val progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{
   max=100
   this.progress=rate
   progressTintList=android.content.res.ColorStateList.valueOf(blue)
   progressBackgroundTintList=android.content.res.ColorStateList.valueOf(themed(0xFFE7EDF5.toInt(),0xFF34445A.toInt()))
  }
  panel.addView(progress,LinearLayout.LayoutParams(-1,dp(9)))
  panel.addView(txt("Всего отметок за всё время: $totalMarks",13,false,themed(0xFF64748B.toInt(),0xFFB7C4D5.toInt())).apply{setPadding(0,dp(16),0,dp(8))})
  panel.addView(actionChip("↗ Поделиться итогами",false){
   val report=buildString{
    append("Мои итоги за ")
    append(SimpleDateFormat("d MMMM",Locale("ru")).format(Date(today)))
    append("\nОтмечено целей: ")
    append(completed)
    append(" из ")
    append(active.size)
    append(" (")
    append(rate)
    append("%)")
    append("\nВсего отметок: ")
    append(totalMarks)
   }
   val shareIntent=Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,report)}
   startActivity(Intent.createChooser(shareIntent,"Поделиться итогами"))
  }.apply{layoutParams=LinearLayout.LayoutParams(-1,dp(44)).apply{topMargin=dp(12)}})
  if(active.isEmpty()){
   panel.addView(txt("Добавь цель, чтобы начать отслеживать ежедневный прогресс.",13,false,0xFF8190A3.toInt()))
  }else{
   active.forEach{habit->
    val checked=habit.completed.contains(today)
    panel.addView(txt((if(checked)"✓  " else "○  ")+habit.title,14,checked,themed(0xFF273449.toInt(),0xFFE5EDF7.toInt())).apply{setPadding(0,dp(5),0,dp(5))})
   }
  }
  panel.addView(actionChip("Закрыть",false){d.dismiss()}.apply{
   layoutParams=LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(16)}
  })
  d.setContentView(panel)
  d.show()
  styleDialog(d)
 }
 private fun showStatsDialog(){
  val d=Dialog(this)
  val panel=LinearLayout(this).apply{orientation=1;setPadding(dp(22),dp(20),dp(22),dp(18));background=rounded(themed(Color.WHITE,0xFF1B2736.toInt()),24)}
  panel.addView(txt("Твоя статистика",22,true,themed(0xFF17243A.toInt(),0xFFF0F4FA.toInt())))
  val totalMarks=items.sumOf{it.completed.distinct().size}
  val today=Calendar.getInstance().apply{set(Calendar.HOUR_OF_DAY,0);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)}
  val todayMarks=items.count{it.completed.contains(today.timeInMillis)}
  val active=items.count{it.end>=System.currentTimeMillis()}
  panel.addView(txt("Целей: $active активных из ${items.size}   •   Отметок всего: $totalMarks",14,false,themed(0xFF64748B.toInt(),0xFFB7C4D5.toInt())).apply{setPadding(0,dp(8),0,dp(4))})
  panel.addView(txt("Сегодня выполнено: $todayMarks из ${items.size}",14,true,blue).apply{setPadding(0,dp(4),0,dp(12))})
  items.forEach{h->
   var cursor=today.clone() as Calendar
   if(!h.completed.contains(cursor.timeInMillis))cursor.add(Calendar.DAY_OF_YEAR,-1)
   var streak=0
   while(h.completed.contains(cursor.timeInMillis)&&streak<3650){streak++;cursor.add(Calendar.DAY_OF_YEAR,-1)}
   panel.addView(txt("${h.title}: серия $streak дн. · ${h.completed.distinct().size} отметок",13,true,themed(0xFF273449.toInt(),0xFFE5EDF7.toInt())).apply{setPadding(0,dp(8),0,dp(4))})
  }
  panel.addView(txt("Последние 7 дней",15,true,themed(0xFF17243A.toInt(),0xFFF0F4FA.toInt())).apply{setPadding(0,dp(16),0,dp(8))})
  for(offset in 6 downTo 0){
   val day=today.clone() as Calendar;day.add(Calendar.DAY_OF_YEAR,-offset)
   val count=items.count{it.completed.contains(day.timeInMillis)}
   val row=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL}
   row.addView(txt(SimpleDateFormat("EEE, dd.MM",Locale("ru")).format(day.time),12,false,themed(0xFF64748B.toInt(),0xFFB7C4D5.toInt())),LinearLayout.LayoutParams(dp(88),-2))
   val bar=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=items.size.coerceAtLeast(1);progress=count;progressTintList=android.content.res.ColorStateList.valueOf(blue);progressBackgroundTintList=android.content.res.ColorStateList.valueOf(themed(0xFFE7EDF5.toInt(),0xFF34445A.toInt()))}
   row.addView(bar,LinearLayout.LayoutParams(0,dp(8),1f))
   row.addView(txt("$count",12,true,blue).apply{gravity=Gravity.END},LinearLayout.LayoutParams(dp(24),-2))
   panel.addView(row,LinearLayout.LayoutParams(-1,dp(25)))
  }
  panel.addView(actionChip("Закрыть",false){d.dismiss()}.apply{layoutParams=LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(16)}})
  d.setContentView(panel);d.show();styleDialog(d)
 }
 private fun showCalendarDialog(){
  val d=Dialog(this)
  val month=Calendar.getInstance().apply{set(Calendar.DAY_OF_MONTH,1)}
  val panel=LinearLayout(this).apply{orientation=1;setPadding(dp(14),dp(16),dp(14),dp(14));background=rounded(themed(Color.WHITE,0xFF1B2736.toInt()),22)}
  val header=txt("",16,true,themed(0xFF17243A.toInt(),0xFFF0F4FA.toInt()))
  val grid=GridLayout(this).apply{columnCount=7}
  fun redraw(){
   header.text=SimpleDateFormat("LLLL yyyy",Locale("ru")).format(month.time).replaceFirstChar{it.uppercase()}
   grid.removeAllViews()
   listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс").forEach{grid.addView(txt(it,10,true,0xFF8491A3.toInt()).apply{gravity=Gravity.CENTER},GridLayout.LayoutParams().apply{width=dp(38);height=dp(28)})}
   repeat((month.get(Calendar.DAY_OF_WEEK)+5)%7){grid.addView(View(this),GridLayout.LayoutParams().apply{width=dp(38);height=dp(38)})}
   for(day in 1..month.getActualMaximum(Calendar.DAY_OF_MONTH)){
    val date=month.clone() as Calendar;date.set(Calendar.DAY_OF_MONTH,day);date.set(Calendar.HOUR_OF_DAY,0);date.set(Calendar.MINUTE,0);date.set(Calendar.SECOND,0);date.set(Calendar.MILLISECOND,0)
    val count=items.count{it.completed.contains(date.timeInMillis)}
    val cell=TextView(this).apply{
     text=if(count>0)"$day\n•" else "$day";gravity=Gravity.CENTER;textSize=12f
     setTextColor(if(count>0)Color.WHITE else themed(0xFF25364B.toInt(),0xFFE0E8F2.toInt()))
     background=pill(if(count>0)0xFF168B68.toInt() else themed(0xFFF0F4F9.toInt(),0xFF26364A.toInt()))
     setOnClickListener{Toast.makeText(this@MainActivity,"${fmt.format(date.time)}: выполнено целей — $count",Toast.LENGTH_SHORT).show()}
    }
    grid.addView(cell,GridLayout.LayoutParams().apply{width=dp(38);height=dp(38);setMargins(dp(1),dp(1),dp(1),dp(1))})
   }
  }
  val top=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
  top.addView(actionChip("‹",false){month.add(Calendar.MONTH,-1);redraw()})
  top.addView(header,LinearLayout.LayoutParams(0,-2,1f).apply{leftMargin=dp(8)})
  top.addView(actionChip("›",false){month.add(Calendar.MONTH,1);redraw()})
  panel.addView(txt("Календарь отметок",19,true,themed(0xFF17243A.toInt(),0xFFF0F4FA.toInt())))
  panel.addView(top);panel.addView(grid)
  panel.addView(txt("Зелёная точка — в этот день была хотя бы одна отметка. Нажми на дату, чтобы увидеть количество.",11,false,0xFF8491A3.toInt()).apply{setPadding(dp(4),dp(10),dp(4),dp(6))})
  panel.addView(actionChip("Готово",false){d.dismiss()}.apply{layoutParams=LinearLayout.LayoutParams(-1,dp(44)).apply{topMargin=dp(8)}})
  redraw();d.setContentView(panel);d.show();styleDialog(d)
 }
 private fun backupJson():String{
  val root=JSONObject()
  root.put("format","habitday-backup-v1")
  root.put("createdAt",System.currentTimeMillis())
  root.put("items",JSONArray(prefs.getString("items","[]")))
  root.put("notes",JSONArray(prefs.getString("notes","[]")))
  return root.toString(2)
 }
 private fun shareBackup(){
  val shareIntent=Intent(Intent.ACTION_SEND).apply{
   type="application/json"
   putExtra(Intent.EXTRA_SUBJECT,"Резервная копия — День за днём")
   putExtra(Intent.EXTRA_TEXT,backupJson())
  }
  startActivity(Intent.createChooser(shareIntent,"Сохранить или отправить копию"))
 }
 private fun copyBackup(){
  val clipboard=getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
  clipboard.setPrimaryClip(ClipData.newPlainText("День за днём — резервная копия",backupJson()))
  Toast.makeText(this,"Резервная копия скопирована. Сохрани текст в надёжном месте.",Toast.LENGTH_LONG).show()
 }
 private fun importBackup(){
  val field=EditText(this).apply{hint="Вставь сюда JSON резервной копии";minLines=5;gravity=Gravity.TOP;setTextSize(13f);setPadding(dp(12),dp(10),dp(12),dp(10));background=rounded(themed(0xFFF2F6FC.toInt(),0xFF26364A.toInt()),12);setTextColor(themed(0xFF243247.toInt(),0xFFEAF1FA.toInt()))}
  AlertDialog.Builder(this).setTitle("Восстановить копию").setMessage("Текущие цели и заметки будут заменены данными из копии.").setView(field)
   .setNegativeButton("Отмена",null)
   .setPositiveButton("Восстановить"){_,_->
    try{
     val root=JSONObject(field.text.toString())
     if(root.optString("format")!="habitday-backup-v1")throw IllegalArgumentException("Неверный формат копии")
     val newItems=root.getJSONArray("items");val newNotes=root.getJSONArray("notes")
     prefs.edit().putString("items",newItems.toString()).putString("notes",newNotes.toString()).apply()
     load();loadNotes();items.filter{it.end>=System.currentTimeMillis()}.forEach{schedule(it)};render()
     Toast.makeText(this,"Копия успешно восстановлена",Toast.LENGTH_LONG).show()
    }catch(e:Exception){Toast.makeText(this,"Не удалось восстановить копию: проверь JSON",Toast.LENGTH_LONG).show()}
   }.show()
 }


 private data class SoundTrack(val id:String,val title:String,val description:String)
 private val soundTracks=listOf(
  SoundTrack("rain_window","Дождь за окном","Мягкий дождь по стеклу"),SoundTrack("ocean_evening","Тихий океан","Ровные морские волны"),
  SoundTrack("forest_morning","Утренний лес","Лесной воздух и птицы"),SoundTrack("soft_fire","Тёплый камин","Уютное потрескивание"),
  SoundTrack("night_crickets","Ночной сад","Сверчки в летнем саду"),SoundTrack("river_stones","Горная река","Течение воды по камням"),
  SoundTrack("wind_pines","Ветер в соснах","Спокойный шелест хвои"),SoundTrack("cafe_murmur","Тихое кафе","Ненавязчивый фоновый гул"),
  SoundTrack("pink_focus","Розовый шум","Мягкий шум для концентрации"),SoundTrack("deep_focus","Глубокий фокус","Низкий ровный звуковой фон"),
  SoundTrack("summer_meadow","Летний луг","Насекомые и лёгкий ветер"),SoundTrack("distant_thunder","Дальний гром","Дождливая атмосфера вдали"),
  SoundTrack("arctic_wind","Полярный ветер","Широкий холодный воздушный шум"),SoundTrack("space_drift","Космический дрейф","Абстрактный электронный эмбиент")
 )
 private fun stopAmbient(){try{ambientPlayer?.stop()}catch(_:Exception){};try{ambientPlayer?.release()}catch(_:Exception){};ambientPlayer=null;playingTrack=null}
 private fun playAmbient(track:SoundTrack,button:TextView){
  if(playingTrack==track.id&&ambientPlayer?.isPlaying==true){stopAmbient();button.text="▶ Слушать";return}
  stopAmbient()
  try{val afd=assets.openFd("audio/"+track.id+".wav");val mp=MediaPlayer();mp.setDataSource(afd.fileDescriptor,afd.startOffset,afd.length);afd.close();mp.isLooping=true
   mp.setOnPreparedListener{it.start();playingTrack=track.id;button.text="Ⅱ Пауза"}
   mp.prepareAsync();ambientPlayer=mp
   Toast.makeText(this,"Загрузка звуковой дорожки…",Toast.LENGTH_SHORT).show()
  }catch(e:Exception){Toast.makeText(this,"Не удалось открыть аудио. Попробуй ещё раз.",Toast.LENGTH_LONG).show();stopAmbient()}
 }
 private fun showSoundLibrary(){
  val d=Dialog(this);val panel=LinearLayout(this).apply{orientation=1;setPadding(dp(18),dp(18),dp(18),dp(16));background=rounded(themed(Color.WHITE,0xFF1B2736.toInt()),22)}
  panel.addView(txt("Офлайн-звуки",22,true,themed(0xFF17243A.toInt(),0xFFF0F4FA.toInt())))
  panel.addView(txt("14 оригинальных звуковых пейзажей. Работают без интернета и повторяются по кругу.",12,false,themed(0xFF718096.toInt(),0xFFB7C4D5.toInt())).apply{setPadding(0,dp(6),0,dp(12))})
  val scroll=ScrollView(this);val rows=LinearLayout(this).apply{orientation=1};scroll.addView(rows);panel.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  soundTracks.forEach{track->val row=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(10),dp(9),dp(8),dp(9));background=pill(themed(0xFFF0F5FB.toInt(),0xFF26364A.toInt()))}
   val info=LinearLayout(this).apply{orientation=1};info.addView(txt(track.title,14,true,themed(0xFF243247.toInt(),0xFFEAF1FA.toInt())));info.addView(txt(track.description,11,false,themed(0xFF718096.toInt(),0xFFAFBBCB.toInt())))
   row.addView(info,LinearLayout.LayoutParams(0,-2,1f));lateinit var playButton:TextView;playButton=actionChip(if(playingTrack==track.id&&ambientPlayer?.isPlaying==true)"Ⅱ Пауза" else "▶ Слушать",false){playAmbient(track,playButton)};row.addView(playButton)
   rows.addView(row,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(7)})
  }
  panel.addView(actionChip("Остановить звук",false){stopAmbient();Toast.makeText(this,"Воспроизведение остановлено",Toast.LENGTH_SHORT).show()}.apply{layoutParams=LinearLayout.LayoutParams(-1,dp(44)).apply{topMargin=dp(8)}})
  panel.addView(actionChip("Закрыть",false){d.dismiss()}.apply{layoutParams=LinearLayout.LayoutParams(-1,dp(42)).apply{topMargin=dp(5)}})
  d.setContentView(panel);d.show();styleDialog(d);d.window?.setLayout((resources.displayMetrics.widthPixels-dp(28)).coerceAtLeast(dp(290)),(resources.displayMetrics.heightPixels-dp(100)).coerceAtLeast(dp(420)))
 }
 private data class HabitPlan(val title:String,val description:String,val days:Int)
 private val habitPlans=listOf(
  HabitPlan("Чтение","10 минут спокойного чтения",7),HabitPlan("Вода и паузы","Регулярные перерывы в течение дня",7),
  HabitPlan("Порядок вокруг","Небольшая уборка одного места",7),HabitPlan("Дневник мыслей","Записывать одну мысль за день",7),
  HabitPlan("Язык каждый день","Повторять несколько новых слов",14),HabitPlan("Рисование","Небольшой творческий набросок",14),
  HabitPlan("Прогулка","Время на свежем воздухе",14),HabitPlan("Цифровой порядок","Разобрать файлы и уведомления",14),
  HabitPlan("Утреннее планирование","Записать три главных дела",14),HabitPlan("Новый навык","Практиковаться понемногу",30),
  HabitPlan("Музыкальная практика","Время любимому инструменту",30),HabitPlan("Осознанный отдых","Выделить время без спешки",30),
  HabitPlan("Благодарность","Записать хорошее событие дня",30),HabitPlan("Творческий проект","Продвигать личный проект шаг за шагом",30),
  HabitPlan("Повторение знаний","Коротко повторять изученное",30),HabitPlan("Планирование недели","Подвести итоги и наметить следующий шаг",30)
 )
 private fun showPlanLibrary(){
  val d=Dialog(this);val panel=LinearLayout(this).apply{orientation=1;setPadding(dp(18),dp(18),dp(18),dp(16));background=rounded(themed(Color.WHITE,0xFF1B2736.toInt()),22)}
  panel.addView(txt("Библиотека планов",21,true,themed(0xFF17243A.toInt(),0xFFF0F4FA.toInt())))
  panel.addView(txt("Готовые идеи на 7, 14 и 30 дней. Добавление создаст цель и ежедневное напоминание в 09:00.",12,false,themed(0xFF718096.toInt(),0xFFB7C4D5.toInt())).apply{setPadding(0,dp(6),0,dp(12))})
  val scroll=ScrollView(this);val rows=LinearLayout(this).apply{orientation=1};scroll.addView(rows);panel.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  habitPlans.forEach{plan->val card=LinearLayout(this).apply{orientation=1;setPadding(dp(12),dp(10),dp(12),dp(10));background=pill(themed(0xFFF0F5FB.toInt(),0xFF26364A.toInt()))}
   card.addView(txt(plan.title,14,true,themed(0xFF243247.toInt(),0xFFEAF1FA.toInt())))
   card.addView(txt(plan.description+" · "+plan.days+" дней",11,false,themed(0xFF718096.toInt(),0xFFAFBBCB.toInt())).apply{setPadding(0,dp(3),0,dp(7))})
   card.addView(actionChip("Добавить план",false){val start=Calendar.getInstance().apply{set(Calendar.HOUR_OF_DAY,0);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)}
    val end=(start.clone() as Calendar).apply{add(Calendar.DAY_OF_YEAR,plan.days)}
    val h=Habit(System.currentTimeMillis(),plan.title,start.timeInMillis,end.timeInMillis,9,0);items.add(h);save();schedule(h);render();d.dismiss()
    Toast.makeText(this,"План «"+plan.title+"» добавлен",Toast.LENGTH_SHORT).show()})
   rows.addView(card,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)})
  }
  panel.addView(actionChip("Закрыть",false){d.dismiss()}.apply{layoutParams=LinearLayout.LayoutParams(-1,dp(44)).apply{topMargin=dp(8)}})
  d.setContentView(panel);d.show();styleDialog(d);d.window?.setLayout((resources.displayMetrics.widthPixels-dp(28)).coerceAtLeast(dp(290)),(resources.displayMetrics.heightPixels-dp(100)).coerceAtLeast(dp(420)))
 }
 private val wallpapers=listOf("aurora","ocean","sunrise","forest","violet","desert","mountain","night","pastel","emerald","cosmos","dawn")
 private fun applyWallpaper(id:String){
  try{val bitmap=assets.open("wallpapers/"+id+".jpg").use{BitmapFactory.decodeStream(it)}
   val root=findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0);root.background=BitmapDrawable(resources,bitmap);prefs.edit().putString("wallpaper",id).apply()
  }catch(e:Exception){Toast.makeText(this,"Не удалось применить фон",Toast.LENGTH_SHORT).show()}
 }
 private fun applySavedWallpaper(){val id=prefs.getString("wallpaper","")?: "";if(id.isNotEmpty())applyWallpaper(id)}
 private fun showWallpaperLibrary(){
  val d=Dialog(this);val panel=LinearLayout(this).apply{orientation=1;setPadding(dp(18),dp(18),dp(18),dp(16));background=rounded(themed(Color.WHITE,0xFF1B2736.toInt()),22)}
  panel.addView(txt("Галерея обоев",21,true,themed(0xFF17243A.toInt(),0xFFF0F4FA.toInt())))
  panel.addView(txt("12 оригинальных фонов, сохранённых в приложении.",12,false,themed(0xFF718096.toInt(),0xFFB7C4D5.toInt())).apply{setPadding(0,dp(5),0,dp(12))})
  val scroll=ScrollView(this);val rows=LinearLayout(this).apply{orientation=1};scroll.addView(rows);panel.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  val names=listOf("aurora" to "Северное сияние","ocean" to "Океан","sunrise" to "Рассвет","forest" to "Лес","violet" to "Фиолетовый вечер","desert" to "Песчаные дюны","mountain" to "Горы","night" to "Звёздная ночь","pastel" to "Пастель","emerald" to "Изумруд","cosmos" to "Космос","dawn" to "Раннее утро")
  names.forEach{pair->val id=pair.first;val title=pair.second
   val row=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(8),dp(7),dp(8),dp(7));background=pill(themed(0xFFF0F5FB.toInt(),0xFF26364A.toInt()))}
   val image=ImageView(this).apply{layoutParams=LinearLayout.LayoutParams(dp(54),dp(76));scaleType=ImageView.ScaleType.CENTER_CROP;setImageDrawable(BitmapDrawable(resources,assets.open("wallpapers/"+id+".jpg").use{BitmapFactory.decodeStream(it)}))}
   row.addView(image);row.addView(txt(title,13,true,themed(0xFF243247.toInt(),0xFFEAF1FA.toInt())).apply{setPadding(dp(10),0,0,0);layoutParams=LinearLayout.LayoutParams(0,-2,1f)})
   row.addView(actionChip("Применить",false){applyWallpaper(id);d.dismiss();Toast.makeText(this,"Фон изменён",Toast.LENGTH_SHORT).show()})
   rows.addView(row,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(7)})
  }
  panel.addView(actionChip("Сбросить фон",false){prefs.edit().remove("wallpaper").apply();findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0).setBackgroundColor(themed(0xFFF4F7FC.toInt(),0xFF101722.toInt()));d.dismiss()})
  panel.addView(actionChip("Закрыть",false){d.dismiss()})
  d.setContentView(panel);d.show();styleDialog(d);d.window?.setLayout((resources.displayMetrics.widthPixels-dp(28)).coerceAtLeast(dp(290)),(resources.displayMetrics.heightPixels-dp(100)).coerceAtLeast(dp(420)))
 }

 private fun rounded(color:Int,radius:Int)=surfaceDrawable(color,radius)
 private fun styleDialog(dialog:Dialog){dialog.window?.let{it.setBackgroundDrawableResource(android.R.color.transparent);it.setLayout((resources.displayMetrics.widthPixels-dp(36)).coerceAtLeast(dp(280)),-2);it.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);it.setDimAmount(0.48f)}}
 private fun dp(v:Int)= (v*resources.displayMetrics.density).toInt()
 private fun pill(color:Int):GradientDrawable {
  val fill=if(darkMode && (Color.red(color)>220 && Color.green(color)>220 && Color.blue(color)>220)) 0xFF2A394C.toInt() else if(darkMode && Color.red(color)>220 && Color.green(color)>225 && Color.blue(color)>235) 0xFF2A394C.toInt() else color
  return GradientDrawable().apply{setColor(if(glassMode) Color.argb(if(darkMode)118 else 145,Color.red(if(darkMode)0xFF26364A.toInt() else fill),Color.green(if(darkMode)0xFF26364A.toInt() else fill),Color.blue(if(darkMode)0xFF26364A.toInt() else fill)) else if(darkMode && fill==color && Color.red(color)>220 && Color.green(color)>220 && Color.blue(color)>220) 0xFF26364A.toInt() else fill);cornerRadius=dp(18).toFloat();if(glassMode)setStroke(dp(1),if(darkMode)0x667EA7D8 else 0x99FFFFFF.toInt())}
 }
 private fun txt(s:String,z:Int,b:Boolean,c:Int)=TextView(this).apply{text=s;textSize=z.toFloat();setTextColor(resolveTextColor(c));if(b)setTypeface(typeface,Typeface.BOLD)}
 private fun actionChip(s:String,danger:Boolean,f:()->Unit)=TextView(this).apply{text=s;textSize=12f;typeface=Typeface.DEFAULT_BOLD;gravity=Gravity.CENTER;setTextColor(if(danger)0xFFD94A55.toInt() else blue);background=pill(if(danger)0xFFFFECEE.toInt() else 0xFFEAF3FF.toInt());setPadding(dp(14),dp(9),dp(14),dp(9));setOnClickListener{f()};layoutParams=LinearLayout.LayoutParams(-2,-2).apply{leftMargin=dp(8)}}
 private fun edit(old:Habit?){
  val name=EditText(this).apply{hint="Например: Читать каждый день";setText(old?.title?:"");textSize=16f;setSingleLine(true);background=rounded(0xFFF2F6FC.toInt(),14);setTextColor(resolveTextColor(0xFF243247.toInt()));setHintTextColor(themed(0xFF8995A6.toInt(),0xFF9BAAC0.toInt()));setPadding(dp(14),dp(12),dp(14),dp(12))}
  val st=Calendar.getInstance().apply{timeInMillis=old?.start?:System.currentTimeMillis()}
  val en=Calendar.getInstance().apply{timeInMillis=old?.end?:System.currentTimeMillis()+7*86400000L}
  val tm=Calendar.getInstance().apply{set(Calendar.HOUR_OF_DAY,old?.hour?:9);set(Calendar.MINUTE,old?.minute?:0)}
  val info=txt("",13,false,0xFF68778B.toInt())
  fun refresh(){info.text="Начало: ${fmt.format(st.time)}\nОкончание: ${fmt.format(en.time)}\nНапоминание: ${String.format("%02d:%02d",tm.get(Calendar.HOUR_OF_DAY),tm.get(Calendar.MINUTE))}"}
  val dates=LinearLayout(this).apply{orientation=1}
  dates.addView(actionChip("Дата начала",false){showDate(st,"Начало"){refresh()}})
  dates.addView(actionChip("Дата окончания",false){showDate(en,"Окончание"){refresh()}})
  dates.addView(actionChip("Время напоминания",false){showTime(tm){refresh()}})
  refresh()
  val saveBtn=actionChip("Сохранить",false){};val cancelBtn=actionChip("Отмена",false){}
  val actions=LinearLayout(this).apply{gravity=Gravity.END;addView(cancelBtn);addView(saveBtn)}
  val box=LinearLayout(this).apply{orientation=1;setPadding(dp(22),dp(20),dp(22),dp(18));background=rounded(0xFFFFFFFF.toInt(),24);addView(txt(if(old==null)"Создать цель" else "Изменить цель",21,true,0xFF17243A.toInt()));addView(txt("Заполни название, выбери даты и время напоминания.",13,false,0xFF8190A3.toInt()).apply{setPadding(0,dp(5),0,dp(14))});addView(name);addView(dates);addView(info);addView(actions)}
  val dialog=Dialog(this).apply{setContentView(box)}
  cancelBtn.setOnClickListener{dialog.dismiss()}
  saveBtn.setOnClickListener{val t=name.text.toString().trim();if(t.isEmpty()){name.error="Введите название";return@setOnClickListener};if(en.timeInMillis<=st.timeInMillis){Toast.makeText(this,"Дата окончания должна быть позже начала",Toast.LENGTH_SHORT).show();return@setOnClickListener};val h=Habit(old?.id?:System.currentTimeMillis(),t,st.timeInMillis,en.timeInMillis,tm.get(Calendar.HOUR_OF_DAY),tm.get(Calendar.MINUTE));if(old!=null)items.removeAll{it.id==old.id};items.add(h);save();schedule(h);render();dialog.dismiss()}
  dialog.show();styleDialog(dialog)
 }
 private fun showTime(cal:Calendar,done:()->Unit){
  var hour=cal.get(Calendar.HOUR_OF_DAY);var minute=cal.get(Calendar.MINUTE)
  val d=Dialog(this);val panel=LinearLayout(this).apply{orientation=1;setPadding(dp(22),dp(20),dp(22),dp(18));background=rounded(0xFFFFFFFF.toInt(),24)}
  panel.addView(txt("Время напоминания",20,true,0xFF17243A.toInt()))
  panel.addView(txt("Выбери удобное время. Мы напомним тебе о цели.",13,false,0xFF8190A3.toInt()).apply{setPadding(0,dp(5),0,dp(16))})
  val values=txt("",32,true,blue).apply{gravity=Gravity.CENTER}
  fun refresh(){values.text=String.format(Locale.getDefault(),"%02d : %02d",hour,minute)}
  fun step(label:String,up:Boolean,change:()->Unit)=actionChip(label,false){change();refresh()}
  val controls=LinearLayout(this).apply{gravity=Gravity.CENTER}
  fun column(label:String,get:()->Int,set:(Int)->Unit,max:Int):LinearLayout{
   val col=LinearLayout(this).apply{orientation=1;gravity=Gravity.CENTER}
   col.addView(txt(label,12,true,0xFF8190A3.toInt()).apply{gravity=Gravity.CENTER})
   col.addView(actionChip("＋",false){set((get()+1)%(max+1));refresh()}.apply{minWidth=dp(64)})
   col.addView(txt("",25,true,0xFF17243A.toInt()).apply{gravity=Gravity.CENTER;tag=label})
   col.addView(actionChip("−",false){set((get()-1+max+1)%(max+1));refresh()}.apply{minWidth=dp(64)})
   return col
  }
  val hcol=column("Часы",{hour},{hour=it},23);val mcol=column("Минуты",{minute},{minute=it},59)
  controls.addView(hcol,LinearLayout.LayoutParams(dp(105),-2));controls.addView(mcol,LinearLayout.LayoutParams(dp(105),-2))
  panel.addView(controls);panel.addView(values.apply{setPadding(0,dp(12),0,dp(6))});refresh()
  val row=LinearLayout(this).apply{gravity=Gravity.END;setPadding(0,dp(14),0,0);addView(actionChip("Отмена",false){d.dismiss()});addView(actionChip("Готово",false){cal.set(Calendar.HOUR_OF_DAY,hour);cal.set(Calendar.MINUTE,minute);done();d.dismiss()})}
  panel.addView(row);d.setContentView(panel);d.show();styleDialog(d)
 }
 private fun showDate(cal:Calendar,title:String,done:()->Unit){val month=Calendar.getInstance().apply{timeInMillis=cal.timeInMillis;set(Calendar.DAY_OF_MONTH,1)};val dialog=Dialog(this);val header=txt("",16,true,0xFF17243A.toInt());val grid=GridLayout(this).apply{columnCount=7};fun redraw(){header.text=SimpleDateFormat("LLLL yyyy",Locale("ru")).format(month.time).replaceFirstChar{it.uppercase()};grid.removeAllViews();listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс").forEach{grid.addView(txt(it,10,true,0xFF8491A3.toInt()).apply{gravity=Gravity.CENTER},GridLayout.LayoutParams().apply{width=dp(38);height=dp(28)})};repeat((month.get(Calendar.DAY_OF_WEEK)+5)%7){grid.addView(View(this),GridLayout.LayoutParams().apply{width=dp(38);height=dp(36)})};for(day in 1..month.getActualMaximum(Calendar.DAY_OF_MONTH)){val v=TextView(this).apply{text="$day";gravity=Gravity.CENTER;textSize=13f;val sel=cal.get(Calendar.YEAR)==month.get(Calendar.YEAR)&&cal.get(Calendar.MONTH)==month.get(Calendar.MONTH)&&cal.get(Calendar.DAY_OF_MONTH)==day;setTextColor(if(sel)Color.WHITE else themed(0xFF25364B.toInt(),0xFFE0E8F2.toInt()));background=if(sel)pill(blue) else android.graphics.drawable.ColorDrawable(Color.TRANSPARENT);setOnClickListener{cal.set(month.get(Calendar.YEAR),month.get(Calendar.MONTH),day);cal.set(Calendar.HOUR_OF_DAY,12);cal.set(Calendar.MINUTE,0);done();dialog.dismiss()}};grid.addView(v,GridLayout.LayoutParams().apply{width=dp(38);height=dp(36)})}};val prev=actionChip("‹",false){month.add(Calendar.MONTH,-1);redraw()};val next=actionChip("›",false){month.add(Calendar.MONTH,1);redraw()};val top=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL;addView(prev);addView(header,LinearLayout.LayoutParams(0,-2,1f));addView(next)};val box=LinearLayout(this).apply{orientation=1;setPadding(dp(14),dp(14),dp(14),dp(10));background=android.graphics.drawable.ColorDrawable(Color.TRANSPARENT);addView(txt(title,18,true,themed(0xFF17243A.toInt(),0xFFF0F4FA.toInt())));addView(top);addView(grid)};redraw();dialog.setContentView(box);dialog.show();dialog.window?.setBackgroundDrawableResource(android.R.color.transparent);dialog.window?.setLayout((resources.displayMetrics.widthPixels-dp(36)).coerceAtLeast(dp(280)),-2)}
 private fun schedule(h:Habit){
  val now=System.currentTimeMillis()
  val trigger=Calendar.getInstance().apply{
   timeInMillis=maxOf(now,h.start)
   set(Calendar.HOUR_OF_DAY,h.hour);set(Calendar.MINUTE,h.minute);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)
   if(timeInMillis<=now)add(Calendar.DAY_OF_YEAR,1)
  }
  if(trigger.timeInMillis>h.end){cancel(h.id);return}
  val i=Intent(this,ReminderReceiver::class.java).putExtra("id",h.id).putExtra("title",h.title).putExtra("start",h.start).putExtra("end",h.end).putExtra("hour",h.hour).putExtra("minute",h.minute)
  val p=PendingIntent.getBroadcast(this,h.id.toInt(),i,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val a=getSystemService(ALARM_SERVICE) as AlarmManager
  if(android.os.Build.VERSION.SDK_INT>=31&&!a.canScheduleExactAlarms()){
   a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,trigger.timeInMillis,p)
   Toast.makeText(this,"Точное время напоминания ограничено Android. Уведомление будет доставлено с возможной задержкой.",Toast.LENGTH_LONG).show()
  }else a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,trigger.timeInMillis,p)
 }
 private fun cancel(id:Long){val p=PendingIntent.getBroadcast(this,id.toInt(),Intent(this,ReminderReceiver::class.java),PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE);if(p!=null)(getSystemService(ALARM_SERVICE) as AlarmManager).cancel(p)}
}