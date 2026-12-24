package com.bunnyhud.habitday
import android.app.*
import android.content.*
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

data class Habit(val id:Long,val title:String,val start:Long,val end:Long,val hour:Int,val minute:Int)
class MainActivity:AppCompatActivity(){
 private val prefs by lazy{getSharedPreferences("habits",MODE_PRIVATE)}
 private val items=mutableListOf<Habit>()
 private lateinit var list:LinearLayout
 private val fmt=SimpleDateFormat("dd.MM.yyyy",Locale.getDefault())
 private val blue=Color.rgb(0,122,255)
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContentView(R.layout.activity_main);list=findViewById(R.id.list);load();findViewById<View>(R.id.infoButton).setOnClickListener{AlertDialog.Builder(this).setTitle("О приложении").setMessage("Создатель: @K1SW7\nРазработка: ChatGPT\nИдея и направление проекта: @K1SW7\nСделано на Kotlin для Android ✨\n\nМаленькие шаги — большие перемены.").setPositiveButton("Понятно",null).show()};findViewById<View>(R.id.addButton).setOnClickListener{edit(null)};if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=0)requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),4);render()}
 override fun onResume(){super.onResume();if(::list.isInitialized)items.filter{it.end>=System.currentTimeMillis()}.forEach{schedule(it)}}
 private fun load(){items.clear();val a=JSONArray(prefs.getString("items","[]"));for(i in 0 until a.length()){val o=a.getJSONObject(i);items.add(Habit(o.getLong("id"),o.getString("title"),o.getLong("start"),o.getLong("end"),o.optInt("hour",9),o.optInt("minute",0)))}}
 private fun save(){val a=JSONArray();items.forEach{h->a.put(JSONObject().put("id",h.id).put("title",h.title).put("start",h.start).put("end",h.end).put("hour",h.hour).put("minute",h.minute))};prefs.edit().putString("items",a.toString()).apply()}
 private fun render(){list.removeAllViews();findViewById<View>(R.id.empty).visibility=if(items.isEmpty())View.VISIBLE else View.GONE;items.sortedByDescending{it.id}.forEach{h->
  val card=LinearLayout(this).apply{orientation=1;setPadding(dp(18),dp(16),dp(18),dp(14));background=getDrawable(R.drawable.card_bg);elevation=dp(2).toFloat()}
  val now=System.currentTimeMillis();val day=((now-h.start).coerceAtLeast(0)/86400000L)+1;val left=((h.end-now).coerceAtLeast(0)/86400000L);val pct=(((now-h.start).coerceAtLeast(0).toDouble()/(h.end-h.start).coerceAtLeast(1))*100).toInt().coerceIn(0,100)
  card.addView(txt(h.title,19,true,0xFF202633.toInt()))
  val badge=txt("ДЕНЬ $day",12,true,blue);badge.background=pill(0xFFE7F2FF.toInt());badge.setPadding(dp(10),dp(5),dp(10),dp(5));card.addView(badge,LinearLayout.LayoutParams(-2,-2).apply{topMargin=dp(8)})
  card.addView(txt("Осталось $left дн.",14,false,0xFF7C8798.toInt()).apply{setPadding(0,dp(9),0,dp(8))})
  val progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;progress=pct;progressTintList=android.content.res.ColorStateList.valueOf(blue);progressBackgroundTintList=android.content.res.ColorStateList.valueOf(0xFFE7EDF5.toInt())}
  card.addView(progress,LinearLayout.LayoutParams(-1,dp(7)))
  card.addView(txt("$pct%  ·  "+fmt.format(Date(h.start))+" — "+fmt.format(Date(h.end)),12,false,0xFF8A94A3.toInt()).apply{setPadding(0,dp(8),0,dp(10))})
  val row=LinearLayout(this).apply{gravity=Gravity.END;orientation=0}
  row.addView(actionChip("Изменить",false){edit(h)})
  row.addView(actionChip("Удалить",true){items.removeAll{it.id==h.id};cancel(h.id);save();render()})
  card.addView(row);list.addView(card,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(13)})
 }}
 private fun dp(v:Int)= (v*resources.displayMetrics.density).toInt()
 private fun pill(color:Int)=GradientDrawable().apply{setColor(color);cornerRadius=dp(50).toFloat()}
 private fun txt(s:String,z:Int,b:Boolean,c:Int)=TextView(this).apply{text=s;textSize=z.toFloat();setTextColor(c);if(b)setTypeface(typeface,Typeface.BOLD)}
 private fun actionChip(s:String,danger:Boolean,f:()->Unit)=TextView(this).apply{text=s;textSize=12f;typeface=Typeface.DEFAULT_BOLD;gravity=Gravity.CENTER;setTextColor(if(danger)0xFFD94A55.toInt() else blue);background=pill(if(danger)0xFFFFECEE.toInt() else 0xFFEAF3FF.toInt());setPadding(dp(14),dp(9),dp(14),dp(9));setOnClickListener{f()};layoutParams=LinearLayout.LayoutParams(-2,-2).apply{leftMargin=dp(8)}}
 private fun edit(old:Habit?){
  val name=EditText(this).apply{hint="Например: Читать каждый день";setText(old?.title?:"");textSize=16f}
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
  val box=LinearLayout(this).apply{orientation=1;setPadding(dp(22),dp(12),dp(22),dp(8));addView(txt(if(old==null)"Новая привычка" else "Изменить привычку",21,true,0xFF17243A.toInt()));addView(name);addView(dates);addView(info);addView(actions)}
  val dialog=AlertDialog.Builder(this).setView(box).create()
  cancelBtn.setOnClickListener{dialog.dismiss()}
  saveBtn.setOnClickListener{val t=name.text.toString().trim();if(t.isEmpty()){name.error="Введите название";return@setOnClickListener};if(en.timeInMillis<=st.timeInMillis){Toast.makeText(this,"Дата окончания должна быть позже начала",Toast.LENGTH_SHORT).show();return@setOnClickListener};val h=Habit(old?.id?:System.currentTimeMillis(),t,st.timeInMillis,en.timeInMillis,tm.get(Calendar.HOUR_OF_DAY),tm.get(Calendar.MINUTE));if(old!=null)items.removeAll{it.id==old.id};items.add(h);save();schedule(h);render();dialog.dismiss()}
  dialog.show()
 }
 private fun showTime(cal:Calendar,done:()->Unit){
  val hh=NumberPicker(this).apply{minValue=0;maxValue=23;value=cal.get(Calendar.HOUR_OF_DAY);setFormatter{String.format("%02d",it)}}
  val mm=NumberPicker(this).apply{minValue=0;maxValue=59;value=cal.get(Calendar.MINUTE);setFormatter{String.format("%02d",it)}}
  val row=LinearLayout(this).apply{gravity=Gravity.CENTER;addView(hh,LinearLayout.LayoutParams(dp(85),dp(140)));addView(txt(":",26,true,blue));addView(mm,LinearLayout.LayoutParams(dp(85),dp(140)))}
  val box=LinearLayout(this).apply{orientation=1;gravity=Gravity.CENTER_HORIZONTAL;setPadding(dp(20),dp(18),dp(20),dp(8));addView(txt("Напоминание",19,true,0xFF17243A.toInt()));addView(row)}
  AlertDialog.Builder(this).setView(box).setNegativeButton("Отмена",null).setPositiveButton("Готово"){_,_->cal.set(Calendar.HOUR_OF_DAY,hh.value);cal.set(Calendar.MINUTE,mm.value);done()}.show()
 }
 private fun showDate(cal:Calendar,title:String,done:()->Unit){
  val month=Calendar.getInstance().apply{timeInMillis=cal.timeInMillis;set(Calendar.DAY_OF_MONTH,1)}
  val dialog=AlertDialog.Builder(this).create();val header=txt("",16,true,0xFF17243A.toInt());val grid=GridLayout(this).apply{columnCount=7}
  fun redraw(){header.text=SimpleDateFormat("LLLL yyyy",Locale("ru")).format(month.time).replaceFirstChar{it.uppercase()};grid.removeAllViews()
   listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс").forEach{grid.addView(txt(it,10,true,0xFF8491A3.toInt()).apply{gravity=Gravity.CENTER},GridLayout.LayoutParams().apply{width=dp(38);height=dp(28)})}
   repeat((month.get(Calendar.DAY_OF_WEEK)+5)%7){grid.addView(View(this),GridLayout.LayoutParams().apply{width=dp(38);height=dp(36)})}
   for(day in 1..month.getActualMaximum(Calendar.DAY_OF_MONTH)){val v=TextView(this).apply{text="$day";gravity=Gravity.CENTER;textSize=13f;val sel=cal.get(Calendar.YEAR)==month.get(Calendar.YEAR)&&cal.get(Calendar.MONTH)==month.get(Calendar.MONTH)&&cal.get(Calendar.DAY_OF_MONTH)==day;setTextColor(if(sel)Color.WHITE else 0xFF25364B.toInt());background=pill(if(sel)blue else Color.TRANSPARENT);setOnClickListener{cal.set(month.get(Calendar.YEAR),month.get(Calendar.MONTH),day);cal.set(Calendar.HOUR_OF_DAY,12);cal.set(Calendar.MINUTE,0);done();dialog.dismiss()}};grid.addView(v,GridLayout.LayoutParams().apply{width=dp(38);height=dp(36)})}
  }
  val prev=actionChip("‹",false){month.add(Calendar.MONTH,-1);redraw()};val next=actionChip("›",false){month.add(Calendar.MONTH,1);redraw()}
  val top=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL;addView(prev);addView(header,LinearLayout.LayoutParams(0,-2,1f));addView(next)}
  val box=LinearLayout(this).apply{orientation=1;setPadding(dp(14),dp(14),dp(14),dp(10));addView(txt(title,18,true,0xFF17243A.toInt()));addView(top);addView(grid)}
  redraw();dialog.setView(box);dialog.show()
 }
 private fun schedule(h:Habit){val i=Intent(this,ReminderReceiver::class.java).putExtra("id",h.id).putExtra("title",h.title).putExtra("start",h.start).putExtra("end",h.end).putExtra("hour",h.hour).putExtra("minute",h.minute);val p=PendingIntent.getBroadcast(this,h.id.toInt(),i,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE);val c=Calendar.getInstance().apply{timeInMillis=System.currentTimeMillis();set(Calendar.HOUR_OF_DAY,h.hour);set(Calendar.MINUTE,h.minute);set(Calendar.SECOND,0);if(timeInMillis<=System.currentTimeMillis())add(Calendar.DAY_OF_YEAR,1)};val a=getSystemService(ALARM_SERVICE) as AlarmManager;if(android.os.Build.VERSION.SDK_INT<31||a.canScheduleExactAlarms())a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,c.timeInMillis,p)else startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))}
 private fun cancel(id:Long){val p=PendingIntent.getBroadcast(this,id.toInt(),Intent(this,ReminderReceiver::class.java),PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE);if(p!=null)(getSystemService(ALARM_SERVICE) as AlarmManager).cancel(p)}
}