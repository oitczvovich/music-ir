package local.music.irtest;
import android.app.Activity;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.hardware.camera2.*;
import android.media.Image;
import android.media.ImageReader;
import android.graphics.*;
import android.util.Size;
import java.io.*;
import java.util.*;

public class Learn extends Activity {
 final Handler ui=new Handler(Looper.getMainLooper());
 CameraManager manager; CameraDevice camera; CameraCaptureSession session; ImageReader reader;
 int target;
 LinearLayout body; TextView status,info,saved; Button side,iso,record; Wave graph;
 Rows.Flash flash=new Rows.Flash(); android.util.Range<Integer> isoRange;
 boolean front=false,active,asked; int generation,gain=0,count,peak; long start,last;
 final Runnable timeout=()->finishScan();
 final Map<Long,String> metadata=new HashMap<>();
 StringBuilder data; String id; int sensitivity; long exposure;
 final int[] speeds={30,60,125,250,500,1000,2000,4000,8000,10000};
 Button fixed;boolean waiting,locked;int seconds=15;long firstTimestamp;
 final Runnable cancelWait=()->{if(waiting){waiting=false;controls(true);record.setEnabled(true);saved.setText("Камера не подтвердила 250 мкс и максимальный ISO. Замер не начат.");}};
 void controls(boolean enabled){for(Button b:new Button[]{fixed,side,iso,speed})b.setEnabled(enabled);}
 void lockCapture(){
  if(session==null||waiting||data!=null)return;
  gain=0;mode=7;waiting=true;iso.setText("ISO авто до "+isoRange.getUpper()+" · изменить");updateMode();controls(false);record.setEnabled(false);
  saved.setText("Проверка выдержки и ISO…");ui.postDelayed(cancelWait,3000);apply(mode);
 }
 boolean fast; long rateStart,firstFrame,lastFrame,lastStatus;int seen,fps;
 final android.util.Range<Integer> sixty=new android.util.Range<>(60,60);
 int bandFrames;
 int step=-1,mode=-1,angle; Button speed; ImageView preview;
 Bitmap bmp=Bitmap.createBitmap(160,90,Bitmap.Config.ARGB_8888);
 int[] pixels=new int[160*90]; int[] score=new int[10];
 android.util.Range<Long> limits;
 CaptureRequest.Builder request; CameraCaptureSession.CaptureCallback callback;
 void apply(int s){
  if(session==null)return;
  try{
   flash=new Rows.Flash();step=s;seen=fps=0;
   if(fast)request.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,sixty);boolean auto=s<0;
   request.set(CaptureRequest.CONTROL_MODE,1);
   request.set(CaptureRequest.CONTROL_AE_MODE,auto?1:0);
   if(!auto){sensitivity=isoRange.clamp(gain==0?Rows.iso(speeds[s],isoRange.getUpper()):gain);exposure=limits.clamp(1000000000L/speeds[s]);request.set(CaptureRequest.SENSOR_EXPOSURE_TIME,exposure);request.set(CaptureRequest.SENSOR_SENSITIVITY,sensitivity);request.set(CaptureRequest.SENSOR_FRAME_DURATION,Math.max(fast?16666666L:33333333L,exposure));}
   session.setRepeatingRequest(request.build(),callback,ui);
  }catch(Exception e){fail("Режим: "+e);}
 }
 void updateMode(){speed.setText(mode<0?"Автоподбор · выбрать выдержку":"1/"+speeds[mode]+" с · изменить");record.setText(mode<0?"Автоподбор и запись · 15 с":"Записать 15 секунд");}
 void showFrame(Image.Plane plane,int width,int height){
  java.nio.ByteBuffer buf=plane.getBuffer();int p=buf.position();
  for(int y=0;y<90;y++)for(int x=0;x<160;x++){
   int val=buf.get(p+(y*height/90)*plane.getRowStride()+(x*width/160)*plane.getPixelStride())&255;
   pixels[y*160+x]=0xff000000|Rows.boost(val)*65793;
  }
  bmp.setPixels(pixels,0,160,0,0,160,90);preview.setImageBitmap(bmp);preview.invalidate();
 }
 int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 TextView text(String s,int size,int color){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setPadding(0,dp(9),0,dp(6));body.addView(v);return v;}
 Button button(String s,Runnable action){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setOnClickListener(v->action.run());body.addView(b,-1,dp(54));return b;}
 class Wave extends View {
  int[] samples; Paint p=new Paint();Path line=new Path();
  Wave(){super(Learn.this);setBackgroundColor(0xff19232d);}
  protected void onDraw(Canvas c){int w=getWidth(),h=getHeight();p.setColor(0xff31404b);p.setStrokeWidth(1);for(int i=1;i<8;i++)c.drawLine(w*i/8f,0,w*i/8f,h,p);
   if(samples==null)return; int low=255,high=0;for(int a:samples){low=Math.min(low,a);high=Math.max(high,a);}line.reset();p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));p.setColor(0xff70ead1);
   for(int i=0;i<samples.length;i++){float x=(float)i*w/(samples.length-1),y=h-4-(h-8)*(samples[i]-low)/(float)Math.max(10,high-low);if(i==0)line.moveTo(x,y);else line.lineTo(x,y);}c.drawPath(line,p);
  }
 }
 public void onCreate(Bundle b){super.onCreate(b);manager=getSystemService(CameraManager.class);
  ScrollView sc=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);sc.setBackgroundColor(0xff11151b);sc.addView(body);setContentView(sc);
  sc.setOnApplyWindowInsetsListener((v,i)->{body.setPadding(dp(18),i.getSystemWindowInsetTop()+dp(8),dp(18),i.getSystemWindowInsetBottom()+dp(20));return i;});
  target=getIntent().getIntExtra("target",0);
  text("ОБУЧЕНИЕ   /   0.12      •      ОПТИКА",13,0xffffbc70);text(Targets.labels[target],22,Color.WHITE);
  text("Найди вспышку, нажми «Захват ИК». Коротко нажимай выбранную кнопку с разными паузами. Затемнение при записи нормально.",15,0xffcad2de);
  status=text("Камера выключена",15,0xff70ead1);preview=new ImageView(this);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);body.addView(preview,dp(150),dp(150));((LinearLayout.LayoutParams)preview.getLayoutParams()).gravity=Gravity.CENTER_HORIZONTAL;
  graph=new Wave();body.addView(graph,-1,dp(72));info=text("Яркость по строкам матрицы",14,Color.WHITE);
  fixed=button("Захват ИК · 1/4000 · 30 с",this::lockCapture);fixed.setTextColor(0xff70ead1);fixed.setEnabled(false);
  record=button("Записать 15 секунд",()->{if(data!=null)finishScan();else begin();});record.setEnabled(false);record.setTextColor(0xffffbc70);
  saved=text("",14,0xffffbc70);
  speed=button("",()->{mode=mode==9?-1:mode+1;updateMode();apply(mode);});updateMode();
  side=button("Фронтальная  ·  сменить",()->{front=!front;gain=0;mode=-1;updateMode();open();});iso=button("ISO авто",()->{if(isoRange==null)return;gain=gain==0?200:gain>=isoRange.getUpper()?0:Math.min(isoRange.getUpper(),gain*2);open();});
  button("Вернуться к пульту",this::finish);
 }
 protected void onResume(){super.onResume();active=true;open();}
 protected void onPause(){active=false;close();super.onPause();}
 public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(active)open();}
 void close(){ui.removeCallbacks(cancelWait);waiting=false;generation++;step=-1;finishScan();controls(true);fixed.setEnabled(false);preview.setImageDrawable(null);record.setEnabled(false);if(session!=null)session.close();session=null;if(camera!=null)camera.close();camera=null;if(reader!=null)reader.close();reader=null;metadata.clear();graph.samples=null;graph.invalidate();}
 void fail(String s){close();status.setText(s);}
 void open(){close();side.setText((front?"Фронтальная":"Основная")+"  ·  сменить");
  if(checkSelfPermission(android.Manifest.permission.CAMERA)!=0){status.setText("Нужен доступ к камере. Разреши его и заново открой обучение.");if(!asked){asked=true;requestPermissions(new String[]{android.Manifest.permission.CAMERA},7);}return;}
  int token=generation;status.setText("Настройка камеры…");info.setText("Ожидание данных");
  try{for(String key:manager.getCameraIdList()){
   CameraCharacteristics c=manager.getCameraCharacteristics(key);
   if(!Objects.equals(c.get(CameraCharacteristics.LENS_FACING),front?CameraCharacteristics.LENS_FACING_FRONT:CameraCharacteristics.LENS_FACING_BACK))continue;
   int[] caps=c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES);boolean manual=false;for(int x:caps)if(x==CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR)manual=true;if(!manual)continue;
   Size best=null;int score=Integer.MAX_VALUE;
   for(Size s:c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP).getOutputSizes(ImageFormat.YUV_420_888)){
    int cost=Math.abs(s.getWidth()-1280)+Math.abs(s.getHeight()-720);if(cost<score){best=s;score=cost;}}
   if(best==null)continue;
   fast=Build.VERSION.SDK_INT>=28 && Arrays.asList(c.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)).contains(sixty) && c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP).getOutputMinFrameDuration(ImageFormat.YUV_420_888,best)<=17000000L;
   id=key;isoRange=c.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE);iso.setText((gain==0?"ISO авто до "+isoRange.getUpper():"ISO "+gain)+" · изменить");limits=c.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE);angle=c.get(CameraCharacteristics.SENSOR_ORIENTATION);preview.setRotation(angle);preview.setScaleY(front?-1:1);
   reader=ImageReader.newInstance(best.getWidth(),best.getHeight(),ImageFormat.YUV_420_888,4);
   reader.setOnImageAvailableListener(r->{if(token!=generation)return;try(Image image=r.acquireNextImage()){if(image!=null)frame(image);}catch(RuntimeException e){fail("Кадр: "+e);}},ui);
   manager.openCamera(key,new CameraDevice.StateCallback(){
    public void onError(CameraDevice d,int code){d.close();if(token==generation)fail("Ошибка камеры: "+code);}
    public void onDisconnected(CameraDevice d){d.close();if(token==generation)fail("Камера отключена");}
    public void onOpened(CameraDevice d){if(token!=generation){d.close();return;}camera=d;configure(token);}
   },ui);return;
  } fail("Не найден ручной режим. Смени камеру.");}catch(Exception e){fail("Камера: "+e);}
 }
 void configure(int token){try{
  Surface target=reader.getSurface();CaptureRequest.Builder b=camera.createCaptureRequest(fast?CameraDevice.TEMPLATE_RECORD:CameraDevice.TEMPLATE_PREVIEW);b.addTarget(target);
  request=b;
  CameraCaptureSession.StateCallback state=new CameraCaptureSession.StateCallback(){
   public void onConfigureFailed(CameraCaptureSession s){if(token==generation)fail("Поток недоступен. Смени камеру.");}
   public void onConfigured(CameraCaptureSession s){if(token!=generation){s.close();return;}session=s;
    try{callback=new CameraCaptureSession.CaptureCallback(){
     public void onCaptureCompleted(CameraCaptureSession s,CaptureRequest req,TotalCaptureResult r){if(token!=generation)return;
      Long ts=r.get(CaptureResult.SENSOR_TIMESTAMP),exp=r.get(CaptureResult.SENSOR_EXPOSURE_TIME),skew=r.get(CaptureResult.SENSOR_ROLLING_SHUTTER_SKEW);Integer actual=r.get(CaptureResult.SENSOR_SENSITIVITY);
      if(waiting && ts!=null && Rows.captureOK(exp,actual,isoRange.getUpper())){
       ui.removeCallbacks(cancelWait);waiting=false;locked=true;firstTimestamp=ts;begin();record.setEnabled(true);
      }
      if(data!=null&&ts!=null)metadata.put(ts,exp+","+actual+","+skew);
      if(SystemClock.elapsedRealtime()-lastStatus>450){lastStatus=SystemClock.elapsedRealtime();
       status.setText((fps==0?"…":fps)+" к/с  ·  "+(exp==null?"?":exp/1000)+" мкс  ·  ISO "+actual);
       android.util.Log.i("MusicIRRate","fps="+fps+" exp="+exp+" iso="+actual+" skew="+skew+" fast="+fast+" step="+step);
      }
     }};apply(mode);}catch(Exception e){fail("Экспозиция: "+e);}
   }
  };
  if(fast){
   b.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,sixty);
   android.hardware.camera2.params.SessionConfiguration config=new android.hardware.camera2.params.SessionConfiguration(0,Collections.singletonList(new android.hardware.camera2.params.OutputConfiguration(target)),getMainExecutor(),state);
   config.setSessionParameters(b.build());camera.createCaptureSession(config);
  }else camera.createCaptureSession(Collections.singletonList(target),state,ui);
 }catch(Exception e){fail("Поток: "+e);}}
 void frame(Image img){
  long stamp=img.getTimestamp();if(seen==0)rateStart=stamp;seen++;
  if(stamp-rateStart>=500000000L){fps=Rows.rate(seen,rateStart,stamp);seen=0;}
  Image.Plane y=img.getPlanes()[0];int[] v=Rows.read(y.getBuffer(),img.getWidth(),img.getHeight(),y.getRowStride(),y.getPixelStride());int edges=Rows.edges(v);long now=SystemClock.elapsedRealtime();
  if(!waiting && data==null){fixed.setEnabled(true);record.setEnabled(true);}
  if(data!=null && (!locked||img.getTimestamp()>=firstTimestamp)){if(count==0)firstFrame=stamp;lastFrame=stamp;data.append(img.getTimestamp());for(int x:v)data.append(',').append(x);data.append('\n');count++;if(Rows.bands(v))bandFrames++;peak=Math.max(peak,edges);}
  if(data!=null&&mode<0){long dt=now-start;int s=Math.min(9,(int)(dt/1500));if(s!=step)apply(s);else if(dt%1500>300)score[s]+=Rows.quality(v);}
  int top=0;for(int x:v)top=Math.max(top,x);boolean blink=flash.update(top,now);
  if(now-last>75){last=now;showFrame(y,img.getWidth(),img.getHeight());graph.samples=v;graph.invalidate();info.setTextColor(blink?0xffffbc70:0xffcad2de);info.setText((blink?"● Вспышка":"○ Уровень")+"  "+top+"   ·   переходы: "+edges+"   ·   "+(Rows.quality(v)>0?"полосы":"нет полос"));if(data!=null){int left=Math.max(0,seconds-(int)((now-start)/1000));
  if(locked)fixed.setText("Осталось "+left+" с  ·  с полосами: "+bandFrames);
  else record.setText("Сохранить сейчас   ·   "+left+" с");}}
 }
 void begin(){if(session==null||waiting)return;seconds=locked?30:15;if(locked){record.setVisibility(View.GONE);fixed.setTextColor(0xff70ead1);}fixed.setEnabled(false);start=SystemClock.elapsedRealtime();bandFrames=count=peak=0;Arrays.fill(score,0);speed.setEnabled(false);metadata.clear();data=new StringBuilder();saved.setText("Идёт замер  ·  нажимай "+Targets.labels[target]);iso.setEnabled(false);side.setEnabled(false);graph.setKeepScreenOn(true);ui.postDelayed(timeout,seconds*1000L);if(!locked)apply(mode<0?0:mode);}
 void finishScan(){if(data==null)return;ui.removeCallbacks(timeout);graph.setKeepScreenOn(false);record.setVisibility(View.VISIBLE);fixed.setText("Захват ИК · 1/4000 · 30 с");iso.setEnabled(true);side.setEnabled(true);speed.setEnabled(true);updateMode();
  boolean wasLocked=locked;locked=false;fixed.setEnabled(true);StringBuilder rows=data;data=null;if(wasLocked){mode=-1;updateMode();if(step>=0)apply(mode);}String result="";
  if(!wasLocked && mode<0){int best=0;for(int j=1;j<10;j++)if(score[j]>score[best])best=j;
   if(score[best]>0&&SystemClock.elapsedRealtime()-start>=14900){mode=best;result="Кандидат: 1/"+speeds[best]+" с · ISO "+(gain==0?Rows.iso(speeds[best],isoRange.getUpper()):gain)+". ";}else result="Нет уверенного выбора. ";
   updateMode();if(step>=0)apply(mode);}
  if(count==0){saved.setText("Нет кадров. Повтори замер.");return;}
  File dir=getExternalFilesDir(null);if(dir==null)dir=getFilesDir();File f=new File(dir,Targets.file(target,System.currentTimeMillis()));
  String header="# target="+Targets.ids[target]+" camera="+id+" width="+reader.getWidth()+" height="+reader.getHeight()+" measured_fps="+Rows.rate(count,firstFrame,lastFrame)+" bands="+bandFrames+" fixed="+wasLocked+" scores="+Arrays.toString(score)+" iso_setting="+gain+"\n# timestamp_ns,exposure_ns,iso,skew_ns,Y0..Yn\n";
  Map<Long,String> meta=new HashMap<>(metadata);metadata.clear();String summary=result+Rows.rate(count,firstFrame,lastFrame)+" к/с · "+count+" кадров · с полосами: "+bandFrames;
  saved.setText("Сохранение…");new Thread(()->{
   try(BufferedWriter w=new BufferedWriter(new FileWriter(f))){w.write(header);for(String line:rows.toString().split("\n")){int i=line.indexOf(',');String t=line.substring(0,i);w.write(t+","+meta.getOrDefault(Long.valueOf(t),",,")+line.substring(i));w.newLine();}}
   catch(Exception e){ui.post(()->saved.setText("Ошибка сохранения: "+e));return;}
   ui.post(()->{if(data==null)saved.setText("Сохранено: "+summary+"\n"+f.getName());});
  }).start();
 }
}
