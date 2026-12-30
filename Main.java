package local.music.irtest;
import android.app.*;
import android.os.*;
import android.hardware.ConsumerIrManager;
import android.view.*;
import android.widget.*;
import android.graphics.drawable.GradientDrawable;
import android.content.Intent;
import android.content.SharedPreferences;
import java.io.*;
import java.util.*;
public class Main extends PlayerPanel {
 final Map<String,int[]> signals=new LinkedHashMap<>();
 final int amber=0xffffbc70, white=0xfff1f3f5, dim=0xffafbbc6, bg=0xff11151b;
 ConsumerIrManager ir; boolean ready;
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 TextView label(String t,int size,int color,int margin){TextView v=new TextView(this);v.setText(t);v.setTextSize(size);v.setTextColor(color);v.setPadding(0,dp(wide?3:margin),0,dp(wide?2:6));body.addView(v);return v;}
 TextView status;
 long irNext;
 final VolumeHold hold=new VolumeHold();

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
     try{ir.transmit(38000,signals.get(key));status.setText("DENON   /   "+title+"  ·  "+(++count));}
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
   b.setText(title);b.setTextSize(items.length>6?13:15);b.setTextColor(white);b.setAllCaps(false);b.setPadding(0,0,0,0);
   GradientDrawable g=new GradientDrawable();g.setCornerRadius(dp(deck?6:11));
   boolean vol=key.equals("up")||key.equals("down");
   g.setColor(deck?(vol?0xffe8bc83:0xff363739):(vol?0xff384757:0xff283440));
   if(deck&&vol)b.setTextColor(0xff241e17);
   if(key.equals("mute"))b.setTextColor(amber);
   if(key.equals("cdplay"))b.setTextColor(0xff73e0c3);
   b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33ffffff),g,null));
   b.setEnabled(ready&&signals.containsKey(key));b.setAlpha(b.isEnabled()?1f:0.4f);
   b.setOnClickListener(v->{
    if(SystemClock.elapsedRealtime()<irNext)return;
    irNext=SystemClock.elapsedRealtime()+350;
    try{ir.transmit(38000,signals.get(key));b.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);}
    catch(RuntimeException e){status.setText("Ошибка ИК: "+e.getMessage());}
   });
   if(key.equals("up")||key.equals("down"))volume(b,key,title);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);lp.setMargins(dp(2),dp(2),dp(2),dp(2));line.addView(b,lp);
  }
 }
 @Override void training(){
  new AlertDialog.Builder(this).setTitle("Обучение · TEAC").setItems(new String[]{"CD","USB","TAPE · Кассета","Все кнопки"},(d,n)->{
   if(n==3)new AlertDialog.Builder(this).setTitle("Что записать с пульта?").setItems(Targets.labels,(dialog,index)->startActivity(new Intent(this,Learn.class).putExtra("target",index))).show();
   else learnSource(new String[]{"CD","USB","Tape"}[n],new String[]{"CD","USB","Кассета"}[n]);
  }).show();
 }
 void learnSource(String source,String title){
   ArrayList<Integer> indices=new ArrayList<>();ArrayList<String> labels=new ArrayList<>();
   File dir=getExternalFilesDir(null);if(dir==null)dir=getFilesDir();String[] files=dir.list();
   for(String op:new String[]{"Play","Stop","REW","FF","Pause","Prev","Next","Tray"}){
    String id="TEAC-"+source+"-"+op;int index=Arrays.asList(Targets.ids).indexOf(id);if(index<0)continue;
    boolean saved=false;if(files!=null)for(String f:files)if(f.endsWith(".csv")&&(f.startsWith(id+"-")||(id.equals("TEAC-CD-Prev")&&f.startsWith("TEAC-CD-REW-"))||(id.equals("TEAC-CD-Next")&&f.startsWith("TEAC-CD-FF-")))){saved=true;break;}
    indices.add(index);labels.add(Targets.labels[index]+(saved?"  ·  есть запись":""));
   }
   new AlertDialog.Builder(this).setTitle(title+" · что записать?").setItems(labels.toArray(new String[0]),(d,n)->startActivity(new android.content.Intent(this,Learn.class).putExtra("target",indices.get(n).intValue()))).setNegativeButton("Отмена",null).show();
 }
 @Override void infrared(){
  try(BufferedReader r=new BufferedReader(new InputStreamReader(getAssets().open("signals")))){String line;while((line=r.readLine())!=null){String[] kv=line.split(":"),seq=kv[1].split(" ");int[] p=new int[seq.length];for(int i=0;i<p.length;i++)p[i]=Integer.parseInt(seq[i]);signals.put(kv[0],p);}}
  catch(IOException e){label("Коды не загружены",16,amber,10);return;}
  ir=getSystemService(ConsumerIrManager.class);if(ir!=null&&ir.hasIrEmitter()){ConsumerIrManager.CarrierFrequencyRange[] ranges=ir.getCarrierFrequencies();if(ranges!=null)for(ConsumerIrManager.CarrierFrequencyRange range:ranges)if(range.getMinFrequency()<=38000&&range.getMaxFrequency()>=38000)ready=true;}
  LinearLayout parent=body;
  if(deck)disc(parent);
  body=card(parent,false);
  status=label(ready?"DENON   /   Усилитель":"Нет доступа к 38 кГц",14,deck?white:amber,3);
  status.setSingleLine(true);
  row("down","− Тише","mute","Mute","up","Громче +");
  row("cd","CD","phono","Phono","aux","AUX","bt","Bluetooth");
  if(!deck)disc(parent);
  body=parent;
  if(!wide)text(parent,"Удерживай − или + для регулировки громкости",12,deck?0xffceac7a:dim).setGravity(Gravity.CENTER);
 }
 void disc(LinearLayout parent){
  body=card(parent,false);
  label("TEAC   /   AD-850   ·   CD",14,deck?white:amber,3);
  row("cdplay","▶ Старт","trial803601fe","Ⅱ Пауза","cdstop","■ Стоп");
  row("cdprev","⏮ Назад","cdnext","⏭ Далее","cdtray","⏏ Лоток");
 }
}
