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
 private var notesPopup:PopupWindow?=null
 private lateinit var list:LinearLayout
 private val fmt=SimpleDateFormat("dd.MM.yyyy",Locale.getDefault())
 private val blue=Color.rgb(0,122,255)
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
  findViewById<View>(R.id.infoButton).setOnClickListener{showAbout()}
  findViewById<View>(R.id.themeButton).setOnClickListener{animateThemeToggle(it)}
  findViewById<View>(R.id.liquidButton).setOnClickListener{val v=it;v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(90).withEndAction{v.animate().scaleX(1.04f).scaleY(1.04f).setDuration(180).setInterpolator(android.view.animation.OvershootInterpolator(2.4f)).withEndAction{prefs.edit().putBoolean("liquid_glass",!glassMode).apply();recreate();overridePendingTransition(android.R.anim.fade_in,android.R.anim.fade_out)}.start()}.start()}
  findViewById<View>(R.id.menuButton).setOnClickListener{showNotesDrawer()}
  findViewById<View>(R.id.addButton).setOnClickListener{edit(null)}
  findViewById<View>(R.id.testNotificationButton).setOnClickListener{testNotification()}
  findViewById<View>(R.id.statsButton).setOnClickListener{showStats()}
  findViewById<View>(R.id.calendarButton).setOnClickListener{showCalendar()}
  findViewById<View>(R.id.achievementsButton).setOnClickListener{showAchievements()}
  findViewById<View>(R.id.backupButton).setOnClickListener{shareBackup()}
  findViewById<View>(R.id.navHome).setOnClickListener{setBottomNavActive(R.id.navHome)}
  findViewById<View>(R.id.navNotes).setOnClickListener{setBottomNavActive(R.id.navNotes);showNotesDrawer()}
  findViewById<View>(R.id.navCalendar).setOnClickListener{setBottomNavActive(R.id.navCalendar);showCalendar()}
  findViewById<View>(R.id.navStats).setOnClickListener{setBottomNavActive(R.id.navStats);showStats()}
  setBottomNavActive(R.id.navHome)
  if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=0)requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),4)
  applyTheme()
  render()
  checkForUpdates()
 }
 private fun setBottomNavActive(activeId:Int){
  val ids=listOf(R.id.navHome,R.id.navNotes,R.id.navCalendar,R.id.navStats)
  ids.forEach{id->
   val v=findViewById<TextView>(id)
   val selected=id==activeId
   v.setTextColor(if(selected)blue else themed(0xFF8491A3.toInt(),0xFF9BAAC0.toInt()))
   v.background=if(selected)surfaceDrawable(themed(0xFFEAF3FF.toInt(),0xFF263B55.toInt()),16) else android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
   v.alpha=if(selected)1f else 0.78f
   v.animate().cancel()
   v.scaleX=1f;v.scaleY=1f
   if(selected)v.animate().scaleX(1.05f).scaleY(1.05f).setDuration(150).setInterpolator(android.view.animation.OvershootInterpolator(2f)).withEndAction{v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()}.start()
  }
 }
 override fun onResume(){super.onResume();if(::list.isInitialized)items.filter{it.end>=System.currentTimeMillis()}.forEach{schedule(it)};if(::list.isInitialized)checkDownloadedUpdate()}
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
 private fun save(){val a=JSONArray();items.forEach{h->a.put(JSONObject().put("id",h.id).put("title",h.title).put("start",h.start).put("end",h.end).put("hour",h.hour).put("minute",h.minute).put("completed",JSONArray(h.completed)))};prefs.edit().putString("items",a.toString()).apply()}
 private fun loadNotes(){notes.clear();val a=JSONArray(prefs.getString("notes","[]"));for(i in 0 until a.length()){val o=a.getJSONObject(i);notes.add(MiniNote(o.getLong("id"),o.optString("title","Заметка"),o.optString("body",""),o.optLong("updated",0)))}}
 private fun saveNotes(){val a=JSONArray();notes.forEach{n->a.put(JSONObject().put("id",n.id).put("title",n.title).put("body",n.body).put("updated",n.updated))};prefs.edit().putString("notes",a.toString()).apply()}
 private fun render(){list.removeAllViews();findViewById<View>(R.id.empty).visibility=if(items.isEmpty())View.VISIBLE else View.GONE;items.sortedByDescending{it.id}.forEach{h->
  val card=LinearLayout(this).apply{orientation=1;setPadding(dp(18),dp(16),dp(18),dp(14));background=rounded(themed(0xFFFFFFFF.toInt(),0xFF1B2736.toInt()),20);elevation=dp(2).toFloat()}
  val now=System.currentTimeMillis();val day=((now-h.start).coerceAtLeast(0)/86400000L)+1;val left=((h.end-now).coerceAtLeast(0)/86400000L);val pct=(((now-h.start).coerceAtLeast(0).toDouble()/(h.end-h.start).coerceAtLeast(1))*100).toInt().coerceIn(0,100)
  card.addView(txt(h.title,19,true,themed(0xFF202633.toInt(),0xFFF0F4FA.toInt())))
  val badge=txt("ДЕНЬ $day",12,true,blue);badge.background=pill(0xFFE7F2FF.toInt());badge.setPadding(dp(10),dp(5),dp(10),dp(5));card.addView(badge,LinearLayout.LayoutParams(-2,-2).apply{topMargin=dp(8)})
  card.addView(txt("Осталось $left дн.",14,false,themed(0xFF7C8798.toInt(),0xFFAFBBCB.toInt())).apply{setPadding(0,dp(9),0,dp(8))})
  val progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;progress=pct;progressTintList=android.content.res.ColorStateList.valueOf(blue);progressBackgroundTintList=android.content.res.ColorStateList.valueOf(0xFFE7EDF5.toInt())}
  card.addView(progress,LinearLayout.LayoutParams(-1,dp(7)))
  card.addView(txt("$pct%  ·  "+fmt.format(Date(h.start))+" — "+fmt.format(Date(h.end)),12,false,0xFF8A94A3.toInt()).apply{setPadding(0,dp(8),0,dp(10))})
  val row=LinearLayout(this).apply{gravity=Gravity.END;orientation=0}
  val today=Calendar.getInstance().apply{set(Calendar.HOUR_OF_DAY,0);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)}.timeInMillis
  val marked=h.completed.contains(today)
  row.addView(actionChip(if(marked)"✓ Сегодня отмечено" else "✓ Отметить сегодня",false){
   val updated=if(marked)h.copy(completed=h.completed.filter{it!=today}) else h.copy(completed=h.completed+today)
   val index=items.indexOfFirst{it.id==h.id};if(index>=0)items[index]=updated
   save();render()
  })
  row.addView(actionChip("Изменить",false){edit(h)})
  row.addView(actionChip("🗑",true){items.removeAll{it.id==h.id};cancel(h.id);save();render()}.apply{contentDescription="Удалить привычку";textSize=20f;setPadding(dp(13),dp(6),dp(13),dp(6))})
  card.addView(row)
  list.addView(card,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(13)})
  card.alpha=0f;card.translationY=dp(12).toFloat()
  card.animate().alpha(1f).translationY(0f).setDuration(260).setStartDelay((list.childCount*35L).coerceAtMost(210L)).setInterpolator(android.view.animation.DecelerateInterpolator()).start()
 }}

 private fun showStats(){
  val total=items.size
  val marked=items.sumOf{it.completed.size}
  val active=items.count{it.end>=System.currentTimeMillis()}
  val d=Dialog(this)
  val box=LinearLayout(this).apply{orientation=1;setPadding(dp(22),dp(22),dp(22),dp(18));background=rounded(themed(0xFFFFFFFF.toInt(),0xFF1B2736.toInt()),24)}
  box.addView(txt("Твоя статистика",22,true,themed(0xFF17243A.toInt(),0xFFF0F4FA.toInt())))
  box.addView(txt("Всего привычек: $total",16,true,blue).apply{setPadding(0,dp(14),0,dp(8))})
  box.addView(txt("Активных целей: $active",16,true,blue).apply{setPadding(0,dp(8),0,dp(8))})
  box.addView(txt("Отмечено дней: $marked",16,true,blue).apply{setPadding(0,dp(8),0,dp(8))})
  box.addView(actionChip("Закрыть",false){d.dismiss()})
  d.setContentView(box);d.show();styleDialog(d)
 }
 private fun showAchievements(){
  val count=items.sumOf{it.completed.size}
  val goals=listOf(Triple("Первый шаг","Сделай первую отметку",count>=1),Triple("Неделя в деле","Собери 7 отметок",count>=7),Triple("Месяц постоянства","Собери 30 отметок",count>=30),Triple("Создатель целей","Создай 3 привычки",items.size>=3))
  val d=Dialog(this);val box=LinearLayout(this).apply{orientation=1;setPadding(dp(22),dp(22),dp(22),dp(18));background=rounded(themed(0xFFFFFFFF.toInt(),0xFF1B2736.toInt()),24)}
  box.addView(txt("Достижения",22,true,themed(0xFF17243A.toInt(),0xFFF0F4FA.toInt())))
  goals.forEach{(name,desc,done)->box.addView(txt((if(done)"🏆  " else "🔒  ")+name,16,true,if(done)blue else 0xFF8190A3.toInt()).apply{setPadding(0,dp(12),0,dp(2))});box.addView(txt(desc,12,false,0xFF8190A3.toInt()))}
  box.addView(actionChip("Готово",false){d.dismiss()}.apply{layoutParams=LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(14)}})
  d.setContentView(box);d.show();styleDialog(d)
 }
 private fun showCalendar(){
  val month=Calendar.getInstance();val d=Dialog(this)
  val box=LinearLayout(this).apply{orientation=1;setPadding(dp(14),dp(16),dp(14),dp(14));background=rounded(themed(0xFFFFFFFF.toInt(),0xFF1B2736.toInt()),22)}
  val header=txt("",17,true,themed(0xFF17243A.toInt(),0xFFF0F4FA.toInt()))
  val grid=GridLayout(this).apply{columnCount=7}
  fun draw(){header.text=SimpleDateFormat("LLLL yyyy",Locale("ru")).format(month.time).replaceFirstChar{it.uppercase()};grid.removeAllViews();listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс").forEach{grid.addView(txt(it,10,true,0xFF8190A3.toInt()).apply{gravity=Gravity.CENTER},GridLayout.LayoutParams().apply{width=dp(38);height=dp(28)})};val first=month.clone() as Calendar;first.set(Calendar.DAY_OF_MONTH,1);repeat((first.get(Calendar.DAY_OF_WEEK)+5)%7){grid.addView(View(this),GridLayout.LayoutParams().apply{width=dp(38);height=dp(36)})};for(day in 1..month.getActualMaximum(Calendar.DAY_OF_MONTH)){val dayCal=month.clone() as Calendar;dayCal.set(Calendar.DAY_OF_MONTH,day);val stamp=dayCal.apply{set(Calendar.HOUR_OF_DAY,0);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)}.timeInMillis;val done=items.any{it.completed.contains(stamp)};val cell=txt(if(done)"$day •" else "$day",12,true,if(done)blue else themed(0xFF243247.toInt(),0xFFE0E8F2.toInt())).apply{gravity=Gravity.CENTER};grid.addView(cell,GridLayout.LayoutParams().apply{width=dp(38);height=dp(36)})}}
  val nav=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL;addView(actionChip("‹",false){month.add(Calendar.MONTH,-1);draw()});addView(header,LinearLayout.LayoutParams(0,-2,1f));addView(actionChip("›",false){month.add(Calendar.MONTH,1);draw()})}
  box.addView(nav);box.addView(grid);box.addView(txt("Синяя точка — день с выполненной привычкой.",11,false,0xFF8190A3.toInt()).apply{setPadding(0,dp(8),0,dp(8))});box.addView(actionChip("Закрыть",false){d.dismiss()})
  draw();d.setContentView(box);d.show();d.window?.setBackgroundDrawableResource(android.R.color.transparent);d.window?.setLayout((resources.displayMetrics.widthPixels-dp(30)).coerceAtLeast(dp(280)),-2)
 }
 private fun shareBackup(){
  val data=JSONObject().put("version",1).put("habits",JSONArray(prefs.getString("items","[]"))).put("notes",JSONArray(prefs.getString("notes","[]"))).toString(2)
  val send=Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_SUBJECT,"Резервная копия — День за днём").putExtra(Intent.EXTRA_TEXT,data)
  startActivity(Intent.createChooser(send,"Сохранить резервную копию"))
 }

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
 private fun showNotesDrawer(){
  lateinit var popup:PopupWindow
  val panel=LinearLayout(this).apply{orientation=1;setPadding(dp(18),dp(20),dp(18),dp(14));background=surfaceDrawable(Color.WHITE,0)}
  val head=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
  head.addView(txt("Мои заметки",20,true,0xFF17243A.toInt()),LinearLayout.LayoutParams(0,-2,1f))
  head.addView(actionChip("＋",false){editNote(null);})
  panel.addView(head)
  panel.addView(txt("Короткие мысли и напоминания",12,false,0xFF8995A6.toInt()).apply{setPadding(0,dp(5),0,dp(14))})
  val scroll=ScrollView(this);val content=LinearLayout(this).apply{orientation=1};scroll.addView(content);panel.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  if(notes.isEmpty())content.addView(txt("Здесь пока пусто.\nНажми «+», чтобы создать заметку.",14,false,0xFF8A96A7.toInt()).apply{gravity=Gravity.CENTER;textAlignment=View.TEXT_ALIGNMENT_CENTER;setPadding(dp(12),dp(35),dp(12),dp(35))})
  notes.sortedByDescending{it.updated}.forEach{n->
   val card=LinearLayout(this).apply{orientation=1;setPadding(dp(13),dp(12),dp(13),dp(10));background=pill(0xFFF1F6FC.toInt())}
   card.addView(txt(n.title,15,true,0xFF243247.toInt()))
   card.addView(txt(n.body,12,false,0xFF718096.toInt()).apply{maxLines=3;setPadding(0,dp(5),0,dp(6))})
   val actions=LinearLayout(this).apply{gravity=Gravity.END}
   actions.addView(actionChip("Открыть",false){editNote(n)})
   actions.addView(actionChip("🗑",true){notes.removeAll{it.id==n.id};saveNotes();popup.dismiss();showNotesDrawer()}.apply{contentDescription="Удалить заметку";textSize=18f;setPadding(dp(12),dp(7),dp(12),dp(7))})
   card.addView(actions);content.addView(card,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(10)})
   card.alpha=0f;card.translationY=dp(10).toFloat()
   card.animate().alpha(1f).translationY(0f).setDuration(240).setStartDelay((content.childCount*35L).coerceAtMost(180L)).setInterpolator(android.view.animation.DecelerateInterpolator()).start()
  }
  popup=PopupWindow(panel,dp(310),-1,true).apply{elevation=dp(18).toFloat();setBackgroundDrawable(surfaceDrawable(Color.WHITE,0));isOutsideTouchable=true;animationStyle=android.R.style.Animation_Activity}
  notesPopup=popup
  popup.showAtLocation(findViewById(android.R.id.content),Gravity.END or Gravity.TOP,0,0)
  panel.translationX=dp(310).toFloat()
  panel.animate().translationX(0f).setDuration(320).setInterpolator(android.view.animation.OvershootInterpolator(0.82f)).start()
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
  footer.addView(actionChip("Сохранить",false){val t=title.text.toString().trim();val b=body.text.toString().trim();if(t.isEmpty()&&b.isEmpty()){title.error="Напиши хотя бы что-нибудь";return@actionChip};val n=MiniNote(old?.id?:System.currentTimeMillis(),t.ifEmpty{"Без названия"},b,System.currentTimeMillis());if(old!=null)notes.removeAll{it.id==old.id};notes.add(n);saveNotes();val reopen=notesPopup?.isShowing==true;notesPopup?.dismiss();dialog.dismiss();if(reopen)showNotesDrawer();Toast.makeText(this,"Заметка сохранена",Toast.LENGTH_SHORT).show()})
  panel.addView(footer);dialog.setContentView(panel);styleDialog(dialog);dialog.show();styleDialog(dialog)
 }
 private fun rounded(color:Int,radius:Int)=surfaceDrawable(color,radius)
 private fun styleDialog(dialog:Dialog){dialog.window?.let{it.setBackgroundDrawableResource(android.R.color.transparent);it.setLayout((resources.displayMetrics.widthPixels-dp(36)).coerceAtLeast(dp(280)),-2);it.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);it.setDimAmount(0.48f)}}
 private fun dp(v:Int)= (v*resources.displayMetrics.density).toInt()
 private fun pill(color:Int):GradientDrawable {
  val fill=if(darkMode && (Color.red(color)>220 && Color.green(color)>220 && Color.blue(color)>220)) 0xFF2A394C.toInt() else if(darkMode && Color.red(color)>220 && Color.green(color)>225 && Color.blue(color)>235) 0xFF2A394C.toInt() else color
  return GradientDrawable().apply{setColor(if(glassMode) Color.argb(if(darkMode)118 else 145,Color.red(if(darkMode)0xFF26364A.toInt() else fill),Color.green(if(darkMode)0xFF26364A.toInt() else fill),Color.blue(if(darkMode)0xFF26364A.toInt() else fill)) else if(darkMode && fill==color && Color.red(color)>220 && Color.green(color)>220 && Color.blue(color)>220) 0xFF26364A.toInt() else fill);cornerRadius=dp(18).toFloat();if(glassMode)setStroke(dp(1),if(darkMode)0x667EA7D8 else 0x99FFFFFF.toInt())}
 }
 private fun txt(s:String,z:Int,b:Boolean,c:Int)=TextView(this).apply{text=s;textSize=z.toFloat();setTextColor(resolveTextColor(c));if(b)setTypeface(typeface,Typeface.BOLD)}
 private fun actionChip(s:String,danger:Boolean,f:()->Unit)=TextView(this).apply{text=s;textSize=12f;typeface=Typeface.DEFAULT_BOLD;gravity=Gravity.CENTER;setTextColor(if(danger)0xFFD94A55.toInt() else blue);background=pill(if(danger)0xFFFFECEE.toInt() else 0xFFEAF3FF.toInt());setPadding(dp(14),dp(9),dp(14),dp(9));setOnClickListener{animate().cancel();scaleX=1f;scaleY=1f;animate().scaleX(0.94f).scaleY(0.94f).setDuration(75).withEndAction{animate().scaleX(1f).scaleY(1f).setDuration(190).setInterpolator(android.view.animation.OvershootInterpolator(2.2f)).start();f()}.start()};layoutParams=LinearLayout.LayoutParams(-2,-2).apply{leftMargin=dp(8)}}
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
 private fun schedule(h:Habit){val i=Intent(this,ReminderReceiver::class.java).putExtra("id",h.id).putExtra("title",h.title).putExtra("start",h.start).putExtra("end",h.end).putExtra("hour",h.hour).putExtra("minute",h.minute);val p=PendingIntent.getBroadcast(this,h.id.toInt(),i,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE);val c=Calendar.getInstance().apply{timeInMillis=System.currentTimeMillis();set(Calendar.HOUR_OF_DAY,h.hour);set(Calendar.MINUTE,h.minute);set(Calendar.SECOND,0);if(timeInMillis<=System.currentTimeMillis())add(Calendar.DAY_OF_YEAR,1)};val a=getSystemService(ALARM_SERVICE) as AlarmManager;if(android.os.Build.VERSION.SDK_INT<31||a.canScheduleExactAlarms())a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,c.timeInMillis,p)}
 private fun cancel(id:Long){val p=PendingIntent.getBroadcast(this,id.toInt(),Intent(this,ReminderReceiver::class.java),PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE);if(p!=null)(getSystemService(ALARM_SERVICE) as AlarmManager).cancel(p)}
}