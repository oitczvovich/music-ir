package local.music.irtest;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.ComponentName;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioPlaybackCaptureConfiguration;
import android.media.AudioRecord;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

/** AIMP-only playback analyzer. No file, network, microphone or virtual display. */
public final class LampCapture extends Service {
  static final String CONSENT="consent";
  private static volatile LampCapture active;
  private static final LampAuto.Session session=new LampAuto.Session();
  static final String TICKET="ticket";
  private static final String STOP="local.music.irtest.STOP_LAMP_CAPTURE";
  private volatile boolean running;
  private String finalStatus;
  private final Handler main=new Handler(Looper.getMainLooper());
  private final LampBle lamp=LampBle.get();
  public IBinder onBind(Intent intent){return null;}
  static int request(){synchronized(LampBle.get()){return active==null?session.request():0;}}
  static void halt(){synchronized(LampBle.get()){
    session.end();LampCapture c=active;if(c!=null)c.running=false;
  }}
  static void nativeScene(){synchronized(LampBle.get()){session.nativeScene();}}
  static boolean resumeMusic(){synchronized(LampBle.get()){
    return active!=null&&active.running&&session.resume();
  }}
  static boolean isRunning(){LampCapture c=active;return c!=null&&c.canEmit(session.epoch());}
  private boolean canEmit(int epoch){return running&&active==this&&session.emits(epoch);}
  private Notification notice(String title){
    android.app.PendingIntent stop=android.app.PendingIntent.getService(this,713,
        new Intent(this,LampCapture.class).setAction(STOP),android.app.PendingIntent.FLAG_IMMUTABLE);
    return new Notification.Builder(this,"lamp_audio").setSmallIcon(android.R.drawable.ic_media_play)
        .setContentTitle(title).setOngoing(true).addAction(android.R.drawable.ic_menu_close_clear_cancel,"Стоп",stop).build();
  }
  @Override public int onStartCommand(Intent intent,int flags,int id){
    if(intent!=null&&STOP.equals(intent.getAction())){
      lamp.clearAndStopMusic();if(active!=this)stopSelf();return START_NOT_STICKY;
    }
    if(active!=null)return START_NOT_STICKY;
    NotificationManager nm=getSystemService(NotificationManager.class);
    nm.createNotificationChannel(new NotificationChannel("lamp_audio","Светомузыка",NotificationManager.IMPORTANCE_LOW));
    startForeground(713,notice("Автосвет · только звук AIMP"));
    Intent consent=intent==null?null:intent.getParcelableExtra(CONSENT);
    synchronized(lamp){
      if(Build.VERSION.SDK_INT<29||consent==null||lamp.device==null||!session.begin(intent.getIntExtra(TICKET,0))){stopSelf();return START_NOT_STICKY;}
      active=this;running=true;
    }
    new Thread(()->capture(consent),"lamp-playback-analysis").start();
    return START_NOT_STICKY;
  }
  private void capture(Intent consent){
    MediaProjection projection=null;
    AudioRecord audio=null;
    try{
      int uid=getPackageManager().getApplicationInfo("com.aimp.player",0).uid;
      projection=getSystemService(MediaProjectionManager.class).getMediaProjection(android.app.Activity.RESULT_OK,consent);
      if(projection==null)throw new IllegalStateException("No projection");
      projection.registerCallback(new MediaProjection.Callback(){public void onStop(){if(active==LampCapture.this)halt();}},main);
      AudioPlaybackCaptureConfiguration capture=new AudioPlaybackCaptureConfiguration.Builder(projection)
          .addMatchingUid(uid).addMatchingUsage(AudioAttributes.USAGE_MEDIA).build();
      AudioFormat format=new AudioFormat.Builder().setSampleRate(48000).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
          .setChannelMask(AudioFormat.CHANNEL_IN_STEREO).build();
      int observedEpoch=-1,recordEpoch=-1;
      short[] frame=new short[3840];
      int used=0,frames=0,signal=0,updates=0;
      long report=SystemClock.elapsedRealtime()+3000;
      int previous=-1;
      LampRhythm rhythm=new LampRhythm();
      long pollAt=0,reconnectAt=0,barAt=0;
      double envelope=0;
      int barPeak=0,markerLed=-1;
      double smoothed=-1;
      LampFrequency frequency=new LampFrequency();
      boolean playing=false,recording=false;
      while(running){
        int epoch=session.epoch();boolean reacts=canEmit(epoch);
        if(observedEpoch!=epoch){
          observedEpoch=epoch;pollAt=0;
          postNotice(epoch,reacts?"Автосвет · звук AIMP":"Сеанс разрешён · анализ выключен");
          if(!reacts)Log.i("LampCapture","ARMED · native scene, analysis off");
        }
        long tick=SystemClock.elapsedRealtime();
        if(reacts&&tick>=pollAt){playing=aimpPlaying();pollAt=tick+550;}
        LampRhythm.Mode mode=lamp.rhythmMode(this);
        boolean linked=lamp.connected,compatible=!linked||lamp.supportsRhythm(mode);
        LampAuto.Action action=LampAuto.action(reacts&&compatible,playing,linked,lamp.device!=null,lamp.gatt==null&&tick>=reconnectAt);
        if(action==LampAuto.Action.CONNECT){
          reconnectAt=tick+15000;
          main.post(()->{if(canEmit(epoch)&&!lamp.connected&&lamp.gatt==null&&lamp.device!=null)lamp.connect(this,lamp.device);});
        }
        if(action!=LampAuto.Action.CAPTURE||(recording&&recordEpoch!=epoch)){
          if(recording){
            audio.release();audio=null;recording=false;used=0;previous=-1;rhythm=new LampRhythm();envelope=0;
            synchronized(lamp){
              if(canEmit(epoch)&&recordEpoch==epoch&&mode==LampRhythm.Mode.BAR)lamp.renderBar(0);
              else if(canEmit(epoch)&&recordEpoch==epoch&&mode==LampRhythm.Mode.FREQUENCY)lamp.renderMarker(-1);
            }
            smoothed=-1;markerLed=-1;
            frames=signal=updates=0;
            Log.i("LampCapture","IDLE playing="+playing+" connected="+lamp.connected);
            if(reacts)postStatus(epoch,compatible?"Автосвет · ждёт AIMP или лампу":"Выбранный режим недоступен для этой лампы");
          }
          SystemClock.sleep(120);continue;
        }
        if(!recording){
          synchronized(lamp){
            if(!canEmit(epoch)||!lamp.connected||!lamp.supportsRhythm(lamp.rhythmMode(this)))continue;
            audio=new AudioRecord.Builder().setAudioFormat(format).setBufferSizeInBytes(32768).setAudioPlaybackCaptureConfig(capture).build();
            audio.startRecording();
            if(audio.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IllegalStateException("No playback capture");
            recordEpoch=epoch;lamp.setPower(this,true);
          }
          recording=true;report=tick+3000;
          Log.i("LampCapture","ACTIVE AIMP playing · lamp power-on requested");
          postStatus(epoch,"AIMP · "+mode.label);
        }
        int n;
        synchronized(lamp){
          if(!canEmit(epoch))continue;
          n=audio.read(frame,used,frame.length-used,AudioRecord.READ_NON_BLOCKING);
        }
        if(n<0)throw new IllegalStateException("AudioRecord.read="+n);
        if(n==0){SystemClock.sleep(10);continue;}
        used+=n;if(used!=frame.length)continue;
        LampRhythm.Frame f=rhythm.measure(frame,used);used=0;frames++;
        if(f.level>=.0015)signal++;
        long now=SystemClock.elapsedRealtime();
        if(mode==LampRhythm.Mode.FREQUENCY){
          previous=-1;
          if(running&&now>=barAt){
            barAt=now+125;
            int position=frequency.position(frame);
            smoothed=position<0?-1:smoothed<0?position:smoothed+.58*(position-smoothed);
            markerLed=(int)Math.round(smoothed);
            synchronized(lamp){if(canEmit(epoch)&&lamp.renderMarker(markerLed))updates++;}
          }
        }else if(mode==LampRhythm.Mode.BAR){
          previous=-1;
          envelope+=(f.level-envelope)*(f.level>envelope?.65:.24);
          if(running&&now>=barAt){
            barAt=now+125;
            int height=LampSegments.height(envelope);
            synchronized(lamp){if(canEmit(epoch)&&lamp.renderBar(height)){updates++;barPeak=Math.max(barPeak,height);}}
          }
        }else{
          int[] rgb=LampRhythm.color(mode,f);
          int packed=(rgb[0]<<16)|(rgb[1]<<8)|rgb[2];
          synchronized(lamp){if(canEmit(epoch)&&packed!=previous){lamp.setColor(this,rgb[0],rgb[1],rgb[2]);previous=packed;updates++;}}
        }
        if(canEmit(epoch)&&now>=report){
          Log.i("LampCapture","mode="+mode+" blocks="+frames+" signal="+signal+" colorUpdates="+updates+" barPeak="+barPeak+" markerLed="+(markerLed+1));
          barPeak=0;
          frames=signal=updates=0;report=now+3000;
        }
      }
    }catch(Exception e){Log.w("LampCapture","Playback capture failed",e);finalStatus="Не удалось получить звук AIMP";}
    finally{
      synchronized(lamp){if(active==this)halt();}
      if(audio!=null)audio.release();
      if(projection!=null)projection.stop();
      main.post(()->{if(active==this){if(finalStatus!=null&&lamp.connected){lamp.status=finalStatus;lamp.fire();}stopSelf();}});
    }
  }
  private boolean aimpPlaying(){
    MediaSessionManager manager=getSystemService(MediaSessionManager.class);
    try{
      for(MediaController c:manager.getActiveSessions(new ComponentName(this,SessionAccess.class))){
        if(!"com.aimp.player".equals(c.getPackageName()))continue;
        PlaybackState state=c.getPlaybackState();
        if(state!=null&&state.getState()==PlaybackState.STATE_PLAYING)return true;
      }
    }catch(SecurityException ex){throw new IllegalStateException("Нет доступа к медиасессии AIMP",ex);}
    return false;
  }
  private void postStatus(int epoch,String message){main.post(()->{if(canEmit(epoch)&&lamp.connected){lamp.status=message;lamp.fire();}});}
  private void postNotice(int epoch,String title){main.post(()->{
    if(active==this&&running&&session.epoch()==epoch)getSystemService(NotificationManager.class).notify(713,notice(title));
  });}
  @Override public void onDestroy(){synchronized(lamp){running=false;if(active==this){session.end();active=null;}}super.onDestroy();}
}