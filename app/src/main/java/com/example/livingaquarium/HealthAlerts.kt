package com.example.livingaquarium

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import kotlin.concurrent.thread

/** Local, opt-in health alerts. The receiver projects the normal save read-only:
 * only the Activity writes gameplay progress. No network, foreground service,
 * exact alarms, or ads. Inexact alarms may be delayed by Android. */
object HealthAlerts {
    private const val CHANNEL="aquarium_health"
    private const val CHECK="com.example.livingaquarium.CHECK_HEALTH"
    const val OPEN_CARE="com.example.livingaquarium.OPEN_CARE"
    const val MASTER_EXTRA="master_test_alert"
    private const val ID=22001
    private const val TEST_ID=22002
    private const val INTERVAL=30L*60000L
    private fun prefs(c:Context)=c.getSharedPreferences("aquarium_health_alerts",Context.MODE_PRIVATE)
    fun enabled(c:Context)=prefs(c).getBoolean("enabled",false)
    fun allowed(c:Context):Boolean{
        if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return false
        val m=c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return if(Build.VERSION.SDK_INT>=24)m.areNotificationsEnabled() else true
    }
    fun ready(c:Context)=enabled(c)&&allowed(c)
    private fun pending(c:Context,flags:Int):PendingIntent? =
        PendingIntent.getBroadcast(c,220,Intent(c,HealthAlertReceiver::class.java).setAction(CHECK),flags or PendingIntent.FLAG_IMMUTABLE)
    fun setEnabled(c:Context,value:Boolean){
        prefs(c).edit().putBoolean("enabled",value).apply()
        if(value)ensureScheduled(c,true)else{
            val m=c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            pending(c,PendingIntent.FLAG_NO_CREATE)?.let{m.cancel(it);it.cancel()}
            (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(ID)
        }
    }
    fun ensureScheduled(c:Context,force:Boolean=false){
        if(!ready(c))return
        if(!force&&pending(c,PendingIntent.FLAG_NO_CREATE)!=null)return
        val alarm=c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi=pending(c,PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        alarm.setInexactRepeating(AlarmManager.ELAPSED_REALTIME_WAKEUP,SystemClock.elapsedRealtime()+15L*60000L,INTERVAL,pi)
    }
    private fun notification(c:Context,title:String,message:String,test:Boolean=false):Boolean {
        if(!allowed(c))return false
        val m=c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if(Build.VERSION.SDK_INT>=26){
            val channel=NotificationChannel(CHANNEL,"Aquarium health",NotificationManager.IMPORTANCE_DEFAULT)
            channel.description="Optional fish illness and critical-health reminders";m.createNotificationChannel(channel)
        }
        val intent=Intent(c,MainActivity::class.java).setAction(OPEN_CARE)
            .putExtra(MASTER_EXTRA,test).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pi=PendingIntent.getActivity(c,if(test)221 else 222,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder=if(Build.VERSION.SDK_INT>=26)Notification.Builder(c,CHANNEL)else Notification.Builder(c)
        val n=builder.setSmallIcon(R.drawable.ic_health_alert).setContentTitle(title).setContentText(message)
            .setStyle(Notification.BigTextStyle().bigText(message)).setContentIntent(pi)
            .setAutoCancel(true).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_REMINDER)
            .setColor(0xff80dad0.toInt()).build()
        return try{m.notify(if(test)TEST_ID else ID,n);true}catch(_:SecurityException){false}
    }
    fun test(c:Context)=notification(c,"Master test · fish health alert","TEST ONLY: Your test fish needs care. Open the test aquarium to inspect it.",true)
    fun check(c:Context){
        if(!ready(c))return
        val now=System.currentTimeMillis()
        val game=GameState(c,true,false)
        game.advance(now)
        val candidates=game.needsCare().filter{it.treatmentHours<=0f||it.health<20f}.sortedBy{it.health}
        val severity=when{candidates.any{it.health<20f}->3;candidates.any{it.illness!=null}->2;candidates.isNotEmpty()->1;else->0}
        val p=prefs(c);val previous=p.getInt("severity",0)
        val previousIds=p.getString("fish_ids","") ?: ""
        val ids=candidates.map{it.id}.sorted().joinToString(",")
        val wait=(now-p.getLong("last_sent",0L)).coerceAtLeast(0L)
        if(severity==0){
            p.edit().putInt("severity",0).putString("fish_ids","").apply()
            (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(ID)
            return
        }
        // Escalate on new illness/critical status. Remind at most daily otherwise.
        if(severity<=previous&&wait<Treasury.HOUR*24&&!(ids!=previousIds&&wait>=Treasury.HOUR*6))return
        val first=candidates.first()
        val count=candidates.size
        val title=when(severity){3->"Aquarium health · critical";2->"Your fish need treatment";else->"Aquarium care reminder"}
        val detail="${game.petName(first)} · ${first.health.toInt()}% health" + (first.illness?.let{" · ${it.label}"} ?: "")
        val body=detail + (if(count>1)" · ${count-1} other fish need care." else ".") + " Open your aquarium to inspect."
        if(notification(c,title,body))p.edit().putInt("severity",severity).putString("fish_ids",ids).putLong("last_sent",now).apply()
    }
}
class HealthAlertReceiver:BroadcastReceiver(){
    override fun onReceive(context:Context,intent:Intent?){
        if(intent?.action==Intent.ACTION_BOOT_COMPLETED||intent?.action==Intent.ACTION_MY_PACKAGE_REPLACED){
            HealthAlerts.ensureScheduled(context,true);return
        }
        val result=goAsync();val app=context.applicationContext
        thread(name="aquarium-health-alert"){try{HealthAlerts.check(app)}catch(_:Exception){}finally{result.finish()}}
    }
}
