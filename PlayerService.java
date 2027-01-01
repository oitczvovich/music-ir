package local.music.irtest;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.media.*;
import android.media.session.*;
import android.os.*;
import java.io.*;
import java.util.concurrent.*;

public final class PlayerService extends Service {
 static volatile String status="Приёмник выключен";
 private volatile boolean stopped;
 private volatile BluetoothServerSocket server;
 private static volatile RemotePolicy.Connections<BluetoothSocket> running;
 private RemotePolicy.Connections<BluetoothSocket> clients;
 static String summary(){
  RemotePolicy.Connections<BluetoothSocket> live=running;
  return status+(live==null?"":" · На связи: "+live.size());
 }
 static void applyPhones(java.util.Set<String> phones){
  RemotePolicy.Connections<BluetoothSocket> live=running;
  if(live!=null)for(BluetoothSocket s:live.update(phones))close(s);
 }
 private final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor();

 private AimpLibrary library;

 public IBinder onBind(Intent i){return null;}
 static void close(Closeable c){try{if(c!=null)c.close();}catch(IOException ignored){}}
 public int onStartCommand(Intent i,int flags,int startId){
  if(clients!=null)return START_NOT_STICKY;
  SharedPreferences prefs=getSharedPreferences("PlayerPanel",0);
  clients=new RemotePolicy.Connections<>(RemotePolicy.restore(prefs.getStringSet("phones",null),prefs.getString("peer",null)));
  running=clients;
  library=new AimpLibrary(this);
  try{
   for(MediaController c:getSystemService(MediaSessionManager.class).getActiveSessions(new ComponentName(this,SessionAccess.class)))
    if(RemotePolicy.id(c.getPackageName())==1){library.load();break;}
  }catch(RuntimeException ignored){}

  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("player","Пульт FiiO",NotificationManager.IMPORTANCE_LOW));
  PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,PlayerPanel.class),PendingIntent.FLAG_IMMUTABLE);
  startForeground(21,new Notification.Builder(this,"player").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("Музыкальный уголок").setContentText("Приём команд Bluetooth · нажми для отключения").setContentIntent(open).setOngoing(true).build());
  status="Запуск…";new Thread(this::listen,"MusicIR receiver").start();return START_NOT_STICKY;
 }
 private void listen(){
  try(BluetoothServerSocket srv=getSystemService(BluetoothManager.class).getAdapter().listenUsingRfcommWithServiceRecord("MusicIR",RemotePolicy.SERVICE)){
   server=srv;if(stopped)return;status="Приёмник включён";
   while(!stopped){
    BluetoothSocket socket=srv.accept();
    BluetoothDevice from=socket.getRemoteDevice();String id=from.getAddress();
    if(stopped||!clients.open(id,from.getBondState()==BluetoothDevice.BOND_BONDED,socket)){
     close(socket);continue;
    }
    new Thread(()->serve(socket,id),"MusicIR phone").start();
   }
  }catch(Exception e){if(!stopped)status="Приёмник остановлен: "+e.getClass().getSimpleName();}
  finally{stopSelf();}
 }
 private void serve(BluetoothSocket socket,String id){
  try(BluetoothSocket s=socket){
     DataInputStream in=new DataInputStream(s.getInputStream());
     DataOutputStream out=new DataOutputStream(s.getOutputStream());
     while(!stopped&&clients.current(id,s)){
     ScheduledFuture<?> deadline=timer.schedule(()->close(s),12,TimeUnit.SECONDS);
     try{
      int magic=in.readInt();boolean art=magic==RemotePolicy.ART_MAGIC;
      if(!art&&magic!=RemotePolicy.MAGIC)break;
      int target=in.readUnsignedByte(),cmd=in.readUnsignedByte();
      if(stopped||target>2||!RemotePolicy.valid(cmd))break;
      String expected=(cmd>=7||(art&&cmd==0))?in.readUTF():"";
      MediaMetadata[] snapshot=art&&cmd==0?new MediaMetadata[1]:null;
      String reply;
      try{
       FutureTask<String> call=new FutureTask<>(()->stopped||!clients.current(id,s)||s.getRemoteDevice().getBondState()!=BluetoothDevice.BOND_BONDED?"Приём остановлен":dispatch(target,cmd,expected,snapshot));
       library.main.post(call);
       try{reply=call.get(5,TimeUnit.SECONDS);}catch(Exception e){call.cancel(false);reply="Ошибка обращения к проигрывателю";}
      }catch(SecurityException ex){reply="Проверь доступ к уведомлениям на FiiO";}catch(RuntimeException ex){reply="Ошибка медиасессии";}
      out.writeUTF(reply);
      if(snapshot!=null){
       byte[] image=reply.startsWith("S\t")&&snapshot[0]!=null?thumbnail(snapshot[0]):EMPTY;
       out.writeInt(image.length);out.write(image);
      }
      out.flush();
     }finally{deadline.cancel(false); }
     }
  }catch(IOException|RejectedExecutionException ignored){}finally{clients.remove(id,socket);}
 }
 private static final byte[] EMPTY=new byte[0];
 private String light(int cmd,String arg){
  if(!RemotePolicy.lampRequest(cmd,arg))return "Неизвестная команда лампы";
  LampBle lamp=LampBle.get();
  if(cmd==RemotePolicy.LIGHT_MANUAL&&!"RESUME".equals(arg))return lamp.manualLight(this,arg);
  if(cmd==RemotePolicy.LIGHT_STOP){
   boolean linked=lamp.connected;lamp.clearAndStopMusic();
   return linked?"Светомузыка остановлена · команда гашения отправлена":"Светомузыка остановлена · лампа не подключена";
  }
  lamp.restoreDevice(this);
  if(lamp.device==null)return "Сначала выбери лампу на FiiO";
  boolean selecting=cmd==RemotePolicy.LIGHT_MODE;
  LampRhythm.Mode mode=selecting?RemotePolicy.lampMode(arg):lamp.rhythmMode(this);
  if(!lamp.supportsRhythm(mode)){
   if(lamp.connected)return "Режим недоступен для этой лампы";
   if(selecting)return "Сначала подключи лампу на FiiO для проверки режима";
  }
  if(selecting)lamp.setRhythmMode(this,mode);
  if(!LampCapture.resumeMusic())return "Режим выбран. На FiiO: Лампа → Запустить выбранный → Начать";
  if(!lamp.connected)return "Светомузыка ждёт подключения лампы на FiiO";
  lamp.status="AIMP · "+mode.label;lamp.fire();
  return "Режим FiiO: "+mode.label;
 }
 // Encode only on the RFCOMM worker. Never resolve arbitrary URLs from a session.
 private byte[] thumbnail(MediaMetadata m){
  try{
   android.graphics.Bitmap b=m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
   if(b==null)b=m.getBitmap(MediaMetadata.METADATA_KEY_ART);
   if(b==null)b=m.getDescription().getIconBitmap();
   if(b==null||b.isRecycled())return EMPTY;
   int w=b.getWidth(),h=b.getHeight();float f=Math.min(1f,320f/Math.max(w,h));
   android.graphics.Bitmap small=android.graphics.Bitmap.createScaledBitmap(b,Math.max(1,Math.round(w*f)),Math.max(1,Math.round(h*f)),true);
   ByteArrayOutputStream buf=new ByteArrayOutputStream();
   for(int quality:new int[]{85,62,40}){
    buf.reset();if(small.compress(android.graphics.Bitmap.CompressFormat.JPEG,quality,buf)&&buf.size()<=RemotePolicy.MAX_ART){
     android.util.Log.i("MusicIR","Cover JPEG bytes="+buf.size());return buf.toByteArray();
    }
   }
  }catch(RuntimeException ignored){}
  return EMPTY;
 }
 private String dispatch(int target,int cmd,String expected,MediaMetadata[] snapshot){
  if(RemotePolicy.lightCommand(cmd))return light(cmd,expected);

  MediaSessionManager manager=getSystemService(MediaSessionManager.class);
  MediaController[] list=new MediaController[3];int active=0,playing=0;
  for(MediaController c:manager.getActiveSessions(new ComponentName(this,SessionAccess.class))){
   int id=RemotePolicy.id(c.getPackageName());PlaybackState p=c.getPlaybackState();
   if(id==0||p==null||p.getState()==PlaybackState.STATE_ERROR)continue;
   if(list[id]!=null&&list[id].getPlaybackState()!=null&&list[id].getPlaybackState().getState()==PlaybackState.STATE_PLAYING)continue;
   list[id]=c;active|=id;if(p.getState()==PlaybackState.STATE_PLAYING)playing|=id;
  }
  int id=RemotePolicy.choose(target,active,playing);
  if(id==0)return active==3?"Выбери проигрыватель":"Запусти нужный проигрыватель на FiiO";
  MediaController c=list[id]; PlaybackState state=c.getPlaybackState();if(state==null||stopped)return "Нет сеанса";
  int volume=RemotePolicy.volumeDirection(cmd);
  if(volume!=0){
   MediaController.PlaybackInfo info=c.getPlaybackInfo();
   if(info==null||info.getVolumeControl()==android.media.VolumeProvider.VOLUME_CONTROL_FIXED
      ||(info.getPlaybackType()==MediaController.PlaybackInfo.PLAYBACK_TYPE_LOCAL&&getSystemService(android.media.AudioManager.class).isVolumeFixed()))
    return "Громкость FiiO фиксирована на этом выходе";
   c.adjustVolume(volume,0);return "FiiO · команда отправлена";
  }
  if(cmd>=8)return id==1?library.handle(c,state,cmd,expected):"Выбери AIMP";
  if(id==1&&cmd==3&&library.next(c))return "Следующий из очереди";
  if(id==1&&cmd==4)library.cancel();
  boolean play=state.getState()==PlaybackState.STATE_PLAYING;
  long[] actions={0,PlaybackState.ACTION_SKIP_TO_PREVIOUS,play?PlaybackState.ACTION_PAUSE:PlaybackState.ACTION_PLAY,PlaybackState.ACTION_SKIP_TO_NEXT,PlaybackState.ACTION_STOP};
  if(cmd!=7&&actions[cmd]!=0&&(state.getActions()&actions[cmd])==0)return "Команда не поддерживается проигрывателем";
  MediaController.TransportControls t=c.getTransportControls();
  switch(cmd){
   case 1:t.skipToPrevious();break;
   case 2:if(play)t.pause();else t.play();break;
   case 3:t.skipToNext();break;
   case 4:t.stop();break;
  }
  String name=id==1?"AIMP":"FiiO Music";
  if(cmd!=0&&cmd!=7)return name+" · команда отправлена";
  MediaMetadata m=c.getMetadata();
  MediaDescription d=m==null?null:m.getDescription();
  String title=d==null?"":clean(d.getTitle());
  String artist=d==null?"":clean(d.getSubtitle());
  String album=m==null?"":clean(m.getString(MediaMetadata.METADATA_KEY_ALBUM));
  String key=title.isEmpty()?"":id+":"+state.getActiveQueueItemId()+":"+title+"\n"+artist+"\n"+album;
  if(snapshot!=null&&RemotePolicy.needArt(key,expected))snapshot[0]=m;
  PlaybackState.CustomAction add=null;boolean saved=false;
  for(PlaybackState.CustomAction a:state.getCustomActions()){
   if(RemotePolicy.add(a.getName()))add=a;
   if("Удалить из избранного".contentEquals(a.getName())||"Remove from favorites".equalsIgnoreCase(a.getName().toString()))saved=true;
  }
  if(cmd==7){
   if(stopped||!RemotePolicy.canSave(expected,key,add!=null&&!saved))return "Трек сменился или добавление недоступно";
   t.sendCustomAction(add,null);return "Запрос отправлен в "+name;
  }
  long duration=m==null?0:m.getLong(MediaMetadata.METADATA_KEY_DURATION);
  float speed=play?state.getPlaybackSpeed():0;
  long pos=RemotePolicy.position(state.getPosition(),state.getLastPositionUpdateTime(),speed,SystemClock.elapsedRealtime(),duration);
  String line=name+(play?" · играет":" · не играет")+"\n"+(title.isEmpty()?"Без названия":title);
  if(id==1){
   CharSequence queueTitle=c.getQueueTitle();String shuffle=AimpLibrary.shuffleLabel(state);
   String detail=(queueTitle==null?"":clean(queueTitle))+(shuffle.isEmpty()?"":" · "+shuffle)+" · Очередь: "+library.queue.size();
   line=detail+"\n"+line;
  }
  if(!artist.isEmpty())line+="\n"+artist;
  if(!album.isEmpty())line+=" · "+album;
  return "S\t"+pos+"\t"+duration+"\t"+speed+"\t"+(saved?2:add!=null?1:0)+"\t"+key+"\t"+line;
 }
 static String clean(CharSequence text){
  if(text==null)return "";
  return text.subSequence(0,Math.min(text.length(),300)).toString().replace('\t',' ').replace('\n',' ').trim();
 }
 public void onDestroy(){stopped=true;if(library!=null)library.close();close(server);if(running==clients)running=null;if(clients!=null)for(BluetoothSocket s:clients.shutdown())close(s);timer.shutdownNow();if(!status.startsWith("Приёмник остановлен:"))status="Приёмник выключен";super.onDestroy();}
}
