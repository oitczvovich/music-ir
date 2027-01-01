package local.music.visualprobe;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.media.audiofx.*;
import android.os.*;
import android.util.Log;
import android.widget.TextView;

public final class Probe extends Activity {
  static final String TAG="AimpFftProbe", AIMP="com.aimp.player";
  final Handler handler=new Handler();
  Visualizer effect;
  int activeId, budget;
  boolean registered;
  final BroadcastReceiver receiver=new BroadcastReceiver(){
    @Override public void onReceive(Context ctx,Intent i){
      if(!AIMP.equals(i.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME)))return;
      int id=i.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION,-1);
      Log.i(TAG,"EVENT "+i.getAction()+" session="+id);
      if(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION.equals(i.getAction())){
        if(id==activeId)release();return;
      }
      if(id>0)probe(id);
    }
  };
  @Override public void onCreate(Bundle state){
    super.onCreate(state);
    TextView t=new TextView(this);t.setText("Диагностика AIMP Music FX · до 90 с. Микрофон не используется. Только счётчики FFT, без записи аудио.");setContentView(t);
    IntentFilter f=new IntentFilter(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION);
    f.addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION);
    registerReceiver(receiver,f);registered=true;Log.i(TAG,"READY listening");
    handler.postDelayed(()->{Log.i(TAG,"END");finish();},90000);
    if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=0)requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},1);
  }
  void probe(int id){
    if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=0){Log.i(TAG,"NO_RECORD_AUDIO");return;}
    release();
    try{
      effect=new Visualizer(id);activeId=id;
      int size=Visualizer.getCaptureSizeRange()[1];
      int set=effect.setCaptureSize(size), on=effect.setEnabled(true);
      Log.i(TAG,"ATTACH id="+id+" set="+set+" enable="+on);
      if(set!=0||on!=0){release();return;}
      budget=12;handler.post(sample);
    }catch(RuntimeException e){Log.w(TAG,"ATTACH_FAILED id="+id,e);release();}
  }
  final Runnable sample=new Runnable(){public void run(){
    if(effect==null)return;
    try{
      byte[] fft=new byte[effect.getCaptureSize()];int result=effect.getFft(fft),count=0,peak=0;
      if(result==0)for(int j=2;j<fft.length;j++){int n=Math.abs((int)fft[j]);if(n!=0)count++;peak=Math.max(peak,n);}
      Log.i(TAG,"FFT status="+result+" nonzero="+count+" peak="+peak);
      if(--budget>0)handler.postDelayed(this,250);else release();
    }catch(RuntimeException e){Log.w(TAG,"FFT_FAILED",e);release();}
  }};
  void release(){handler.removeCallbacks(sample);if(effect!=null)effect.release();effect=null;activeId=0;}
  @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);release();if(registered)unregisterReceiver(receiver);super.onDestroy();}
}
