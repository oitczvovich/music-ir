package local.music.irtest;
import android.app.*;
import android.os.*;
import android.hardware.ConsumerIrManager;
import android.view.*;
import android.widget.*;
import android.graphics.drawable.GradientDrawable;
import android.content.SharedPreferences;
import java.io.*;
import java.util.*;
public class Main extends Activity {
 final Map<String,int[]> signals=new LinkedHashMap<>();
 final int amber=0xffffbc70, white=0xfff1f3f5, dim=0xffafbbc6, bg=0xff11151b;
 LinearLayout body; ConsumerIrManager ir; SharedPreferences prefs; boolean ready;
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 TextView label(String t,int size,int color,int margin){TextView v=new TextView(this);v.setText(t);v.setTextSize(size);v.setTextColor(color);v.setPadding(0,dp(margin),0,dp(6));body.addView(v);return v;}
 TextView status;
 long next;
 final VolumeHold hold=new VolumeHold();
 final Handler ui=new Handler(Looper.getMainLooper());
 Runnable repeat;
 void stopHold(){hold.stop();if(repeat!=null)ui.removeCallbacks(repeat);repeat=null;}
 protected void onPause(){stopHold();super.onPause();}
 public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(!focus)stopHold();}
 void volume(Button b,String key,String title){
  b.setOnTouchListener((v,e)->{
   int a=e.getActionMasked();
   if(a!=MotionEvent.ACTION_MOVE || e.getX()<0 || e.getY()<0 || e.getX()>=v.getWidth() || e.getY()>=v.getHeight())stopHold();
   return false;
  });
  b.setOnLongClickListener(v->{
   stopHold();if(!b.isPressed()||!hold.start(key))return true;
   repeat=new Runnable(){int count;
    public void run(){
     if(this!=repeat||!b.isPressed()||!b.hasWindowFocus()||!b.isShown())return;
     if(!hold.take()){status.setText("Для продолжения нажми заново");stopHold();return;}
     try{ir.transmit(38000,signals.get(key));status.setText(title+"  ·  "+(++count));}
     catch(RuntimeException e){stopHold();status.setText("Ошибка ИК: "+e.getMessage());return;}
     ui.postDelayed(this,180);
    }
   };repeat.run();return true;
  });
 }

 void row(String... items){
  LinearLayout line=new LinearLayout(this);body.addView(line);
  for(int j=0;j<items.length;j+=2){
   String key=items[j],title=items[j+1];Button b=new Button(this);
   b.setText(title);b.setTextSize(17);b.setTextColor(white);b.setAllCaps(false);b.setPadding(0,0,0,0);
   GradientDrawable g=new GradientDrawable();g.setCornerRadius(dp(15));g.setColor(key.equals("trial803601fe")?0xff205547:0xff29384a);b.setBackground(g);
   b.setEnabled(ready&&signals.containsKey(key));b.setAlpha(b.isEnabled()?1f:0.4f);
   b.setOnClickListener(v->{
    if(SystemClock.elapsedRealtime()<next)return;
    next=SystemClock.elapsedRealtime()+350;
    try{ir.transmit(38000,signals.get(key));status.setText("Отправлено: "+title);b.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);}
    catch(RuntimeException e){status.setText("Ошибка ИК: "+e.getMessage());}
   });
   if(key.equals("up")||key.equals("down"))volume(b,key,title);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(62),1);lp.setMargins(dp(3),dp(4),dp(3),dp(4));line.addView(b,lp);
  }
 }
 void learnSource(String source,String title){
  Button button=new Button(this);button.setAllCaps(false);button.setText(title+"   ·   обучить кнопки  →");button.setTextColor(amber);
  button.setOnClickListener(v->{
   ArrayList<Integer> indices=new ArrayList<>();ArrayList<String> labels=new ArrayList<>();
   File dir=getExternalFilesDir(null);if(dir==null)dir=getFilesDir();String[] files=dir.list();
   for(String op:new String[]{"Play","Stop","REW","FF","Pause","Prev","Next","Tray"}){
    String id="TEAC-"+source+"-"+op;int index=Arrays.asList(Targets.ids).indexOf(id);if(index<0)continue;
    boolean saved=false;if(files!=null)for(String f:files)if(f.endsWith(".csv")&&(f.startsWith(id+"-")||(id.equals("TEAC-CD-Prev")&&f.startsWith("TEAC-CD-REW-"))||(id.equals("TEAC-CD-Next")&&f.startsWith("TEAC-CD-FF-")))){saved=true;break;}
    indices.add(index);labels.add(Targets.labels[index]+(saved?"  ·  есть запись":""));
   }
   new AlertDialog.Builder(this).setTitle(title+" · что записать?").setItems(labels.toArray(new String[0]),(d,n)->startActivity(new android.content.Intent(this,Learn.class).putExtra("target",indices.get(n).intValue()))).setNegativeButton("Отмена",null).show();
  });body.addView(button);
 }
 public void onCreate(Bundle state){super.onCreate(state);prefs=getSharedPreferences("tested",0);
  ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(bg);body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);scroll.addView(body);setContentView(scroll);
  scroll.setOnApplyWindowInsetsListener((v,i)->{body.setPadding(dp(20),dp(20)+i.getSystemWindowInsetTop(),dp(36),dp(30)+i.getSystemWindowInsetBottom());return i;});
  label("ИК-ПУЛЬТ    /    0.12",13,amber,6);label("Музыкальный уголок",26,white,0);
  try(BufferedReader r=new BufferedReader(new InputStreamReader(getAssets().open("signals")))){String line;while((line=r.readLine())!=null){String[] kv=line.split(":"),seq=kv[1].split(" ");int[] p=new int[seq.length];for(int i=0;i<p.length;i++)p[i]=Integer.parseInt(seq[i]);signals.put(kv[0],p);}}
  catch(IOException e){label("Коды не загружены",16,amber,10);return;}
  ir=getSystemService(ConsumerIrManager.class);if(ir!=null&&ir.hasIrEmitter()){ConsumerIrManager.CarrierFrequencyRange[] ranges=ir.getCarrierFrequencies();if(ranges!=null)for(ConsumerIrManager.CarrierFrequencyRange range:ranges)if(range.getMinFrequency()<=38000&&range.getMaxFrequency()>=38000)ready=true;}
  status=label(ready?"ИК готов  ·  38 кГц":"Нет доступа к 38 кГц",14,amber,0);
  label("Denon   /   Громкость",18,white,15);
  row("down","− Тише","mute","Mute","up","Громче +");
  label("Вход усилителя",16,dim,10);
  row("cd","CD","phono","Phono");row("aux","AUX","bt","Bluetooth");
  label("CD здесь выбирает вход, а не запускает диск.",14,dim,4);
  label("TEAC   /   CD",18,white,14);
  row("cdplay","▶ Старт","trial803601fe","Ⅱ Пауза","cdstop","■ Стоп");
  row("cdprev","⏮ Назад","cdnext","⏭ Далее","cdtray","⏏ Лоток");
  label("Запись с пульта RC-1329",16,dim,10);
  learnSource("USB","USB");learnSource("Tape","TAPE · Кассета");learnSource("CD","CD");
  Button learn=new Button(this);learn.setAllCaps(false);learn.setText("Обучение  ·  выбрать кнопку  →");learn.setTextColor(amber);
  learn.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Что записать с пульта?").setItems(Targets.labels,(dialog,index)->startActivity(new android.content.Intent(this,Learn.class).putExtra("target",index))).setNegativeButton("Отмена",null).show());body.addView(learn);
  label("Записи сохраняются для расшифровки. Новые кнопки не добавляются автоматически.",14,dim,2);
 }
}
