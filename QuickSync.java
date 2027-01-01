package local.music.irtest;

import android.app.Service;
import android.content.*;
import android.os.*;

/** Updates the visible mini-remote without keeping a Bluetooth connection or wake lock. */
public final class QuickSync extends Service {
 static boolean running;
 private boolean alive,registered;
 private int misses;
 private final Handler ui=new Handler(Looper.getMainLooper());
 static boolean canPoll(Context c){
  return running&&QuickKeys.shouldRefresh(QuickRemote.enabled(c),
      c.getSystemService(PowerManager.class).isInteractive(),PlayerPanel.activePanel!=null);
 }
 private final Runnable tick=new Runnable(){public void run(){
  if(!alive||!QuickRemote.enabled(QuickSync.this)){stopSelf();return;}
  if(!getSystemService(PowerManager.class).isInteractive())return;
  if(!canPoll(QuickSync.this)){ui.postDelayed(this,QuickKeys.refreshDelay(true));return;}
  QuickRemote.sync(QuickSync.this,ok->{
   if(!alive||!QuickRemote.enabled(QuickSync.this))return;
   if(ok)misses=0;
   else if(canPoll(QuickSync.this)&&++misses==2)QuickRemote.track(QuickSync.this,"");
   if(getSystemService(PowerManager.class).isInteractive())schedule(QuickKeys.refreshDelay(ok));
  });
 }};
 private void schedule(long delay){ui.removeCallbacks(tick);ui.postDelayed(tick,delay);}
 private final BroadcastReceiver screen=new BroadcastReceiver(){public void onReceive(Context c,Intent i){
  if(Intent.ACTION_SCREEN_ON.equals(i.getAction()))schedule(0L);
  else if(Intent.ACTION_SCREEN_OFF.equals(i.getAction()))ui.removeCallbacks(tick);
 }};
 @Override public int onStartCommand(Intent intent,int flags,int id){
  if(alive)return START_NOT_STICKY;
  try{startForeground(QuickRemote.ID,QuickRemote.notification(this));}
  catch(SecurityException e){stopSelf();return START_NOT_STICKY;}
  if(!QuickRemote.enabled(this)||PlayerPanel.receiver()){stopSelf();return START_NOT_STICKY;}
  IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_ON);f.addAction(Intent.ACTION_SCREEN_OFF);
  if(Build.VERSION.SDK_INT>=33)registerReceiver(screen,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(screen,f);
  registered=true;alive=running=true;schedule(0L);return START_NOT_STICKY;
 }
 @Override public IBinder onBind(Intent intent){return null;}
 @Override public void onDestroy(){
  alive=running=false;ui.removeCallbacksAndMessages(null);if(registered)unregisterReceiver(screen);
  stopForeground(QuickRemote.enabled(this)?STOP_FOREGROUND_DETACH:STOP_FOREGROUND_REMOVE);
  super.onDestroy();
 }
}
