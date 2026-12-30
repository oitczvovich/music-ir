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
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("PlayerPanel",0);}
 static boolean enabled(Context c){return prefs(c).getBoolean(ENABLED,false);}
 static void set(Context c,boolean on){
  prefs(c).edit().putBoolean(ENABLED,on).apply();
  if(on)show(c);else c.getSystemService(NotificationManager.class).cancel(ID);
 }
 static void show(Context c){
  if(PlayerPanel.receiver()||!enabled(c))return;
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  if(!nm.areNotificationsEnabled())return;
  NotificationChannel channel=new NotificationChannel(CHANNEL,"Мини-пульт",NotificationManager.IMPORTANCE_DEFAULT);
  channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);channel.setSound(null,null);channel.enableVibration(false);channel.setShowBadge(false);
  nm.createNotificationChannel(channel);
  String pkg=c.getPackageName();
  RemoteViews bar=new RemoteViews(pkg,c.getResources().getIdentifier("quick_remote","layout",pkg));
  for(String action:new String[]{"prev","next","down"}){
   Intent intent=new Intent(c,QuickRemote.class).setAction(action);
   PendingIntent tap=PendingIntent.getBroadcast(c,ID,intent,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
   bar.setOnClickPendingIntent(c.getResources().getIdentifier("quick_"+action,"id",pkg),tap);
  }
  Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(android.R.drawable.ic_media_play)
   .setContentTitle("Музыкальный уголок").setContentText("FiiO · Назад / Далее     Denon · Тише")
   .setVisibility(Notification.VISIBILITY_PUBLIC).setOnlyAlertOnce(true).setOngoing(true).setShowWhen(false)
   .setStyle(new Notification.DecoratedCustomViewStyle()).setCustomContentView(bar).setCustomBigContentView(bar).build();
  nm.notify(ID,n);
 }
 private static void lower(Context c)throws IOException{
  ConsumerIrManager ir=c.getSystemService(ConsumerIrManager.class);
  if(ir==null||!ir.hasIrEmitter())throw new IOException();
  int[] data=QuickKeys.down(c.getAssets().open("signals"));
  ir.transmit(38000,data);
 }
 private static boolean skip(Context c,int cmd)throws IOException{
  SharedPreferences p=prefs(c);String address=p.getString("peer",null);
  BluetoothAdapter adapter=c.getSystemService(BluetoothManager.class).getAdapter();
  if(address==null||adapter==null||!adapter.isEnabled())return false;
  BluetoothDevice device=adapter.getRemoteDevice(address);
  if(device.getBondState()!=BluetoothDevice.BOND_BONDED)return false;
  try(BluetoothSocket s=device.createRfcommSocketToServiceRecord(RemotePolicy.SERVICE)){
   Runnable timeout=()->PlayerService.close(s);ui.postDelayed(timeout,6500);
   try{
    s.connect();if(!enabled(c)||!address.equals(p.getString("peer",null)))return false;
    QuickKeys.send(new DataOutputStream(s.getOutputStream()),p.getInt("mode",0),cmd);
    String response=new DataInputStream(s.getInputStream()).readUTF();
    return response.endsWith(" · команда отправлена")||response.equals("Следующий из очереди");
   }finally{ui.removeCallbacks(timeout);}
  }
 }
 @Override public void onReceive(Context context,Intent intent){
  Context c=context.getApplicationContext();String action=intent.getAction();int cmd=QuickKeys.command(action);
  if(cmd==0||PlayerPanel.receiver()||!enabled(c))return;
  if(cmd>0&&PlayerPanel.activePanel!=null){PlayerPanel.activePanel.send(cmd);return;}
  AtomicBoolean busy=cmd<0?irBusy:trackBusy;
  if(busy.get()||gate.waitMs(action,SystemClock.elapsedRealtime())>0||!busy.compareAndSet(false,true))return;
  PendingResult result=goAsync();
  new Thread(()->{
   boolean ok=false;
   try{
    if(!enabled(c))return;
    if(cmd<0){lower(c);ok=true;}else ok=skip(c,cmd);
   }catch(IOException|RuntimeException e){android.util.Log.w("MusicIRQuick",action+": "+e.getClass().getSimpleName());}
   finally{
    android.util.Log.i("MusicIRQuick",action+" returned="+ok);
    if(!ok&&enabled(c))ui.post(()->Toast.makeText(c,cmd<0?"ИК недоступен":"Проверь связь с FiiO",Toast.LENGTH_SHORT).show());
    busy.set(false);result.finish();
   }
  },"MusicIR quick").start();
 }
}
