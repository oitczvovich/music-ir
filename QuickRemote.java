package local.music.irtest;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.hardware.ConsumerIrManager;
import android.os.*;
import android.widget.RemoteViews;
import android.widget.Toast;
import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class QuickRemote extends BroadcastReceiver {
 static final String CHANNEL="quick_remote", ENABLED="quickEnabled";
 static final int ID=34;
 private static final Handler ui=new Handler(Looper.getMainLooper());
 private static final AtomicBoolean trackBusy=new AtomicBoolean(),irBusy=new AtomicBoolean();
 private static final IrGate gate=new IrGate();
 private static final String[] TRANSPORT={"prev","toggle","next"}, VOLUME={"down","mute","up"};
 private static String lastTitle="",lastArtist="",lastKey="",lastPeer;
 private static int lastMode=-1,lastFavorite;
 private static PendingIntent favoriteTap;
 private static boolean lastPlaying,autoBusy;
 private static Runnable afterPoll;
 static boolean ownsTransport(){return trackBusy.get();}
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("PlayerPanel",0);}
 static boolean enabled(Context c){return prefs(c).getBoolean(ENABLED,false);}
 static void set(Context c,boolean on){
  prefs(c).edit().putBoolean(ENABLED,on).apply();
  if(on)start(c);else{c.stopService(new Intent(c,QuickSync.class));lastTitle=lastArtist=lastKey="";lastFavorite=0;lastPlaying=false;c.getSystemService(NotificationManager.class).cancel(ID);}
 }
 static void start(Context c){
  show(c);
  if(PlayerPanel.receiver()||!enabled(c)||!c.getSystemService(NotificationManager.class).areNotificationsEnabled())return;
  if(Build.VERSION.SDK_INT>=31&&c.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)!=android.content.pm.PackageManager.PERMISSION_GRANTED)return;
  try{if(!QuickSync.running)c.startForegroundService(new Intent(c,QuickSync.class));}
  catch(RuntimeException e){android.util.Log.w("MusicIRQuick","Sync start: "+e.getClass().getSimpleName());}
 }
 static void track(Context c,String reply){
  if(!enabled(c))return;
  SharedPreferences p=prefs(c);String address=p.getString("peer",null);int mode=p.getInt("mode",0);
  String title=QuickKeys.title(reply),artist=QuickKeys.artist(reply),key=QuickKeys.trackKey(reply);
  boolean playing=QuickKeys.playing(reply);int favorite=QuickKeys.favorite(reply);
  if(title.equals(lastTitle)&&artist.equals(lastArtist)&&key.equals(lastKey)&&favorite==lastFavorite&&playing==lastPlaying&&java.util.Objects.equals(address,lastPeer)&&mode==lastMode)return;
  lastTitle=title;lastArtist=artist;lastKey=key;lastFavorite=favorite;lastPlaying=playing;lastPeer=address;lastMode=mode;show(c);
 }
 static void show(Context c){
  if(PlayerPanel.receiver()||!enabled(c))return;
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  if(!nm.areNotificationsEnabled())return;
  nm.notify(ID,notification(c));
 }
 static Notification notification(Context c){
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  NotificationChannel channel=new NotificationChannel(CHANNEL,"Мини-пульт",NotificationManager.IMPORTANCE_DEFAULT);
  channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);channel.setSound(null,null);channel.enableVibration(false);channel.setShowBadge(false);
  nm.createNotificationChannel(channel);
  String pkg=c.getPackageName();
  SharedPreferences p=prefs(c);
  boolean same=java.util.Objects.equals(lastPeer,p.getString("peer",null))&&lastMode==p.getInt("mode",0);
  String title=same?(lastArtist.isEmpty()?lastTitle:lastArtist+" — "+lastTitle):"";
  if(title.isEmpty())title="Мини-пульт FiiO";
  RemoteViews bar=controls(c,pkg,"quick_remote",title,false,same&&lastPlaying),big=controls(c,pkg,"quick_remote_expanded",title,true,same&&lastPlaying);
  if(favoriteTap!=null){favoriteTap.cancel();favoriteTap=null;}
  int star=c.getResources().getIdentifier("quick_favorite","id",pkg);
  if(same&&lastFavorite==1){
   Intent intent=new Intent(c,QuickRemote.class).setAction("favorite").putExtra("track",lastKey).putExtra("peer",lastPeer).putExtra("mode",lastMode);
   favoriteTap=PendingIntent.getBroadcast(c,ID,intent,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_CANCEL_CURRENT);
  }
  for(RemoteViews view:new RemoteViews[]{bar,big}){
   view.setViewVisibility(star,same&&lastFavorite!=0?android.view.View.VISIBLE:android.view.View.GONE);
   view.setTextViewText(star,lastFavorite==2?"★":"☆");
   view.setContentDescription(star,lastFavorite==2?"Трек уже в избранном":"Добавить трек в избранное");
   if(favoriteTap!=null)view.setOnClickPendingIntent(star,favoriteTap);
  }
  return new Notification.Builder(c,CHANNEL).setSmallIcon(c.getResources().getIdentifier("quick_badge","drawable",pkg))
   .setContentTitle("Музыкальный уголок").setContentText(title)
   .setVisibility(Notification.VISIBILITY_PUBLIC).setOnlyAlertOnce(true).setOngoing(true).setShowWhen(false)
   .setStyle(new Notification.DecoratedCustomViewStyle()).setCustomContentView(bar).setCustomBigContentView(big).build();
 }
 private static RemoteViews controls(Context c,String pkg,String layout,String title,boolean expanded,boolean playing){
  RemoteViews bar=new RemoteViews(pkg,c.getResources().getIdentifier(layout,"layout",pkg));
  int titleId=c.getResources().getIdentifier("quick_title","id",pkg);
  bar.setTextViewText(titleId,title);
  bar.setOnClickPendingIntent(titleId,PendingIntent.getBroadcast(c,ID,new Intent(c,QuickRemote.class).setAction("refresh"),PendingIntent.FLAG_IMMUTABLE));
  int toggle=c.getResources().getIdentifier("quick_toggle","id",pkg);
  bar.setImageViewResource(toggle,c.getResources().getIdentifier("quick_play_pause","drawable",pkg));
  bar.setContentDescription(toggle,playing?"Пауза":"Воспроизвести");
  for(String action:TRANSPORT)bind(c,bar,action);
  if(expanded)for(String action:VOLUME)bind(c,bar,action);
  return bar;
 }
 private static void bind(Context c,RemoteViews bar,String action){
  Intent intent=new Intent(c,QuickRemote.class).setAction(action);
  PendingIntent tap=PendingIntent.getBroadcast(c,ID,intent,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  bar.setOnClickPendingIntent(c.getResources().getIdentifier("quick_"+action,"id",c.getPackageName()),tap);
 }
 private static void irVolume(Context c,int cmd)throws IOException{
  ConsumerIrManager ir=c.getSystemService(ConsumerIrManager.class);
  if(ir==null||!ir.hasIrEmitter())throw new IOException();
  int[] data=QuickKeys.ir(c.getAssets().open("signals"),cmd);
  ir.transmit(38000,data);
 }
 private static boolean skip(Context c,int cmd,String key,String boundPeer,int boundMode,boolean automatic)throws IOException{
  SharedPreferences p=prefs(c);String address=p.getString("peer",null);
  BluetoothAdapter adapter=c.getSystemService(BluetoothManager.class).getAdapter();
  if(address==null||adapter==null||!adapter.isEnabled())return false;
  BluetoothDevice device=adapter.getRemoteDevice(address);
  if(device.getBondState()!=BluetoothDevice.BOND_BONDED)return false;
  try(BluetoothSocket s=device.createRfcommSocketToServiceRecord(RemotePolicy.SERVICE)){
   Runnable timeout=()->PlayerService.close(s);ui.postDelayed(timeout,automatic?2000:6500);
   try{
    s.connect();if(!enabled(c)||!address.equals(p.getString("peer",null))||(automatic&&!QuickSync.canPoll(c)))return false;
    int mode=p.getInt("mode",0);
    DataOutputStream out=new DataOutputStream(s.getOutputStream());DataInputStream in=new DataInputStream(s.getInputStream());
    if(cmd!=QuickKeys.REFRESH){
     if(cmd==7){if(!address.equals(boundPeer)||mode!=boundMode||key==null||key.isEmpty())return false;QuickKeys.sendFavorite(out,mode,key);}
     else QuickKeys.send(out,mode,cmd);
     String response=in.readUTF();
     boolean done=response.endsWith(" · команда отправлена")||response.equals("Следующий из очереди");
     if(!done)ui.post(()->{if(enabled(c))Toast.makeText(c,response,Toast.LENGTH_SHORT).show();});
     if(!done&&cmd!=7)return true;
    }
    if(cmd<=3||cmd==7||cmd==QuickKeys.REFRESH){
     if(cmd!=QuickKeys.REFRESH)SystemClock.sleep(350);
     try{
      out.writeInt(RemotePolicy.MAGIC);out.writeByte(mode);out.writeByte(0);out.flush();
      String snapshot=in.readUTF();
      ui.post(()->{
       if((!automatic||QuickSync.canPoll(c))&&address.equals(p.getString("peer",null))&&mode==p.getInt("mode",0)){
        if(automatic&&!lastKey.equals(QuickKeys.trackKey(snapshot)))android.util.Log.i("MusicIRQuick","Track refreshed automatically");
        track(c,snapshot);
       }
      });
     }catch(IOException error){if(cmd==QuickKeys.REFRESH)throw error;}
    }
    return true;
   }finally{ui.removeCallbacks(timeout);}
  }
 }
 static void sync(Context c,java.util.function.Consumer<Boolean> finished){
  if(!trackBusy.compareAndSet(false,true)){finished.accept(true);return;}
  autoBusy=true;
  new Thread(()->{
   boolean ok=false;
   try{ok=skip(c,QuickKeys.REFRESH,null,null,-1,true);}
   catch(IOException|RuntimeException ignored){}
   finally{
    final boolean success=ok;
    ui.post(()->{
     trackBusy.set(false);autoBusy=false;
     Runnable queued=afterPoll;afterPoll=null;if(queued!=null)queued.run();
     finished.accept(success);
    });
   }
  },"MusicIR status").start();
 }
 private static boolean throughPanel(int cmd,String key,String boundPeer,int boundMode){
  PlayerPanel panel=PlayerPanel.activePanel;
  if(cmd<=0||panel==null)return false;
  if(cmd==7)panel.notificationFavorite(key,boundPeer,boundMode);
  else panel.send(cmd==QuickKeys.REFRESH?0:cmd);
  return true;
 }
 private static boolean favoriteAllowed(int cmd,String key,String boundPeer,int boundMode){
  return cmd!=7||(lastFavorite==1&&QuickKeys.sameFavorite(key,boundPeer,boundMode,lastKey,lastPeer,lastMode));
 }
 @Override public void onReceive(Context context,Intent intent){
  Context c=context.getApplicationContext();String action=intent.getAction();int cmd=QuickKeys.command(action);
  if(cmd==0||PlayerPanel.receiver()||!enabled(c))return;
  String key=intent.getStringExtra("track"),boundPeer=intent.getStringExtra("peer");int boundMode=intent.getIntExtra("mode",-1);
  if(!favoriteAllowed(cmd,key,boundPeer,boundMode))return;
  AtomicBoolean busy=cmd<0?irBusy:trackBusy;
  if(cmd>0&&autoBusy){
   if(afterPoll!=null)return;
   PendingResult result=goAsync();
   afterPoll=()->QuickKeys.afterPoll(enabled(c)&&favoriteAllowed(cmd,key,boundPeer,boundMode),
      ()->{boolean used=throughPanel(cmd,key,boundPeer,boundMode);if(used)result.finish();return used;},
      ()->{if(!busy.compareAndSet(false,true)){result.finish();return;}run(c,action,cmd,key,boundPeer,boundMode,busy,result);},result::finish);
   return;
  }
  if(throughPanel(cmd,key,boundPeer,boundMode))return;
  if(busy.get()||gate.waitMs(action,SystemClock.elapsedRealtime())>0||!busy.compareAndSet(false,true))return;
  run(c,action,cmd,key,boundPeer,boundMode,busy,goAsync());
 }
 private static void run(Context c,String action,int cmd,String key,String boundPeer,int boundMode,AtomicBoolean busy,PendingResult result){
  new Thread(()->{
   boolean ok=false;
   try{
    if(!enabled(c))return;
    if(cmd<0){irVolume(c,cmd);ok=true;}else ok=skip(c,cmd,key,boundPeer,boundMode,false);
   }catch(IOException|RuntimeException e){android.util.Log.w("MusicIRQuick",action+": "+e.getClass().getSimpleName());}
   finally{
    android.util.Log.i("MusicIRQuick",action+" returned="+ok);
    if(!ok&&enabled(c))ui.post(()->Toast.makeText(c,cmd<0?"ИК недоступен":RemotePolicy.volumeDirection(cmd)!=0?"Нет ответа. Проверь связь и обновление MusicIR на FiiO":"Проверь связь с FiiO",Toast.LENGTH_SHORT).show());
    busy.set(false);result.finish();
   }
  },"MusicIR quick").start();
 }
}
