package local.music.captureprobe;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import android.util.Log;
import android.widget.TextView;

public final class Probe extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        TextView info = new TextView(this);
        info.setText("Тест AIMP: один сеанс, три коротких чтения с паузами. Только счётчики; без записи звука, микрофона и видео.");
        info.setTextSize(20);
        setContentView(info);
        if (state != null) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
        } else ask();
    }
    private void ask() {
        try {
            startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(), 2);
        } catch (RuntimeException e) {
            Log.e("AimpProbe", "No system consent activity", e);
        }
    }
    @Override public void onRequestPermissionsResult(int code, String[] p, int[] g) {
        super.onRequestPermissionsResult(code,p,g);
        if (code == 1 && g.length == 1 && g[0] == PackageManager.PERMISSION_GRANTED) ask();
    }
    @Override protected void onActivityResult(int request, int code, Intent data) {
        super.onActivityResult(request,code,data);
        if (request != 2 || code != RESULT_OK || data == null) return;
        startForegroundService(new Intent(this,Capture.class).putExtra("consent",data));
        finish();
    }

    public static final class Capture extends Service {
        private final Handler timer=new Handler(Looper.getMainLooper());
        private volatile boolean running;
        @Override public IBinder onBind(Intent intent) { return null; }
        @Override public int onStartCommand(Intent intent,int flags,int id) {
            if (running) return START_NOT_STICKY;
            NotificationManager nm=getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel("test","Тест AIMP",NotificationManager.IMPORTANCE_LOW));
            startForeground(1,new Notification.Builder(this,"test").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("Тест звука AIMP · до 12 секунд").build());
            Intent consent=intent==null?null:intent.getParcelableExtra("consent");
            if(consent==null){stopSelf();return START_NOT_STICKY;}
            running=true;
            timer.postDelayed(()->running=false,12000);
            new Thread(()->measure(consent,id),"aimp-probe").start();
            return START_NOT_STICKY;
        }
        private void measure(Intent consent,int id) {
            MediaProjection projection=null;
            AudioRecord record=null;
            try {
                projection=getSystemService(MediaProjectionManager.class).getMediaProjection(RESULT_OK,consent);
                if(projection==null)throw new IllegalStateException("No projection");
                projection.registerCallback(new MediaProjection.Callback(){@Override public void onStop(){running=false;}},timer);
                int uid=getPackageManager().getApplicationInfo("com.aimp.player",0).uid;
                AudioPlaybackCaptureConfiguration config=new AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUid(uid).addMatchingUsage(AudioAttributes.USAGE_MEDIA).build();
                AudioFormat format=new AudioFormat.Builder().setSampleRate(48000).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_IN_STEREO).build();
                for(int phase=1;phase<=3&&running;phase++){
                  long samples=0,nonzero=0;
                  record=new AudioRecord.Builder().setAudioFormat(format).setBufferSizeInBytes(32768).setAudioPlaybackCaptureConfig(config).build();
                  record.startRecording();
                  short[] buffer=new short[4096];
                  long until=SystemClock.elapsedRealtime()+2000;
                  while(running&&SystemClock.elapsedRealtime()<until){
                    int count=record.read(buffer,0,buffer.length,AudioRecord.READ_NON_BLOCKING);
                    if(count<0)throw new IllegalStateException("AudioRecord.read="+count);
                    for(int i=0;i<count;i++)if(buffer[i]!=0)nonzero++;
                    samples+=count;
                    if(count==0)SystemClock.sleep(10);
                  }
                  record.release();record=null;
                  Log.i("AimpProbe","PHASE "+phase+" record=released samples="+samples+" nonzero="+nonzero);
                  if(!running||nonzero==0)throw new IllegalStateException("No signal or revoked at phase "+phase);
                  if(phase<3)SystemClock.sleep(1200);
                  else Log.i("AimpProbe","PASS three recorders on one projection");
                }
            } catch(Exception e){Log.e("AimpProbe","FAIL",e);}
            finally {if(record!=null)record.release();if(projection!=null)projection.stop();running=false;stopSelf(id);}
        }
        @Override public void onDestroy(){running=false;super.onDestroy();}
    }
}