package local.music.irtest;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class PlayerPanel extends Activity {
 boolean wide,deck;
 TextView by,source;Button playKey,queueKey;String full="";
 final String[] looks={"Винил","Hi-Fi"};
 void appearance(){
  new AlertDialog.Builder(this).setTitle("Оформление").setSingleChoiceItems(looks,deck?1:0,(d,i)->{
   d.dismiss();if(deck==(i==1))return;
   getSharedPreferences("PlayerPanel",0).edit().putString("appearance",i==1?"deck":"vinyl").apply();recreate();
  }).show();
 }

 LinearLayout body; TextView info,local,device;Button shuffle;TextView link,clock; ProgressBar bar; Button star;
 boolean visible; int generation,queued=-1,selected; long base=-1,duration,stamp,next;float speed;String key="";
 static boolean receiver(){return Build.MODEL.toUpperCase(Locale.ROOT).contains("M11 PLUS");}
 BluetoothAdapter adapter;String peer;boolean busy;
 volatile BluetoothSocket current;
 final Handler ui=new Handler(Looper.getMainLooper());
 final Runnable refresh=new Runnable(){public void run(){if(!visible)return;
  if(receiver())local.setText(PlayerService.summary());
  else {
   tick();
   if(peer!=null&&!busy&&SystemClock.elapsedRealtime()>=next)send(0);
  }
  ui.postDelayed(this,500);}};
 int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 TextView label(String s){TextView v=new TextView(this);v.setTextColor(0xfff1f3f5);v.setTextSize(16);v.setText(s);v.setPadding(0,dp(wide?2:9),0,dp(wide?2:6));body.addView(v);return v;}
 Button button(String text,Runnable action){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setOnClickListener(v->action.run());body.addView(b);return b;}
 LinearLayout card(LinearLayout parent,boolean music){
  LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
  int top=deck?0xff2e2f31:music?0xff203d3b:0xff19222b;
  int bottom=deck?0xff202123:music?0xff15262d:top;
  android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{top,bottom});
  bg.setCornerRadius(dp(deck?10:19));bg.setStroke(dp(1),deck?0xff444547:music?0xff31504d:0xff303a45);box.setBackground(bg);
  box.setPadding(dp(8),dp(wide?2:6),dp(8),dp(wide?4:8));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(wide?4:5);parent.addView(box,lp);return box;
 }
 TextView text(LinearLayout line,String s,int size,int color){
  TextView v=new TextView(this);v.setText(s);v.setTextColor(color);v.setTextSize(size);v.setSingleLine(true);v.setEllipsize(android.text.TextUtils.TruncateAt.END);line.addView(v);return v;
 }
 ImageView logo(int size){ImageView v=new ImageView(this);v.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));v.setLayoutParams(new LinearLayout.LayoutParams(dp(size),dp(size)));return v;}
 Record discView;ImageView coverView;FrameLayout sleeve;String artKey="";boolean spinning,preferDisc;
 static android.graphics.Bitmap decode(byte[] data){
  if(data.length==0)return null;
  android.graphics.BitmapFactory.Options o=new android.graphics.BitmapFactory.Options();o.inJustDecodeBounds=true;
  android.graphics.BitmapFactory.decodeByteArray(data,0,data.length,o);
  if(o.outWidth<1||o.outHeight<1||o.outWidth>320||o.outHeight>320)return null;
  return android.graphics.BitmapFactory.decodeByteArray(data,0,data.length);
 }
 void updateSleeve(){
  boolean picture=!artKey.isEmpty()&&!preferDisc;
  coverView.setVisibility(picture?View.VISIBLE:View.GONE);discView.setVisibility(picture?View.GONE:View.VISIBLE);
  discView.setSpinning(RemotePolicy.spin(visible,spinning,picture));
  sleeve.setContentDescription(picture?"Обложка · показать винил":"Винил · показать обложку");
 }
 final class Record extends View {
  android.animation.ObjectAnimator rotation;
  void setSpinning(boolean run){
   if(!run){if(rotation!=null){rotation.cancel();rotation=null;}return;}
   if(rotation!=null)return;
   float angle=getRotation()%360;rotation=android.animation.ObjectAnimator.ofFloat(this,"rotation",angle,angle+360f);
   rotation.setDuration(1800);rotation.setRepeatCount(android.animation.ValueAnimator.INFINITE);
   rotation.setInterpolator(new android.view.animation.LinearInterpolator());rotation.start();
  }
  protected void onDetachedFromWindow(){setSpinning(false);super.onDetachedFromWindow();}
  Record(){super(PlayerPanel.this);}
  protected void onDraw(android.graphics.Canvas c){
   android.graphics.Paint ink=new android.graphics.Paint(1);float r=getWidth()/2f;c.translate(r,r);
   ink.setShader(new android.graphics.SweepGradient(0,0,new int[]{0xff090e12,0xff495765,0xff101419,0xff080d12,0xff434c56,0xff090e12},new float[]{0,.14f,.22f,.5f,.64f,1}));
   c.drawCircle(0,0,r,ink);ink.setShader(null);ink.setStyle(android.graphics.Paint.Style.STROKE);ink.setColor(0x33ffffff);ink.setStrokeWidth(r/70);
   for(int i=4;i<12;i++)c.drawCircle(0,0,r*i/12,ink);
   ink.setStyle(android.graphics.Paint.Style.FILL);ink.setColor(0xffffb357);c.drawCircle(0,0,r*.31f,ink);ink.setColor(0xff141923);c.drawCircle(0,0,r*.065f,ink);
   ink.setStrokeWidth(r*.046f);ink.setStrokeCap(android.graphics.Paint.Cap.ROUND);c.drawLine(-r*.11f,-r*.17f,r*.11f,-r*.17f,ink);
   ink.setColor(0xfffce4b8);c.drawCircle(0,r*.18f,r*.05f,ink);
  }
 }
 void showTrack(String msg){
  full=msg;PanelData data=new PanelData(msg);spinning=data.playing;updateSleeve();info.setText(data.title.isEmpty()?"FiiO":data.title);by.setText(!wide&&by.getMaxLines()>2?PanelData.creditLines(data.by):data.by);source.setText(data.source);
  playKey.setText(data.playing?"Ⅱ":"▶");queueKey.setText(data.count.isEmpty()?"Очередь":"Очередь · "+data.count);
 }
 void infrared(){}
 void training(){}
 final String[] modes={"Авто","AIMP","FiiO Music"};
 private void quickSettings(){
  boolean active=QuickRemote.enabled(this);
  AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle("Мини-пульт на экране блокировки")
   .setMessage("Название трека, избранное, назад, пауза / пуск и далее. Разверни уведомление для кнопок громкости и Mute усилителя Denon. Если Android показывает уведомление на экране блокировки, трек и кнопки доступны любому, кто держит телефон.")
   .setNegativeButton("Отмена",null).setPositiveButton(active?"Выключить":"Включить",(d,i)->{
    if(active){QuickRemote.set(this,false);return;}
    if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0){
     requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},74);return;
    }
    if(!getSystemService(NotificationManager.class).areNotificationsEnabled()){notificationSettings();return;}
    QuickRemote.set(this,true);
   });
  b.setNeutralButton("Уведомления",(d,i)->notificationSettings()).show();
 }
 private void notificationSettings(){
  try{startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()));}
  catch(RuntimeException e){toast("Разреши уведомления в настройках Android");}
 }
 @Override public void onRequestPermissionsResult(int code,String[] names,int[] grants){
  super.onRequestPermissionsResult(code,names,grants);
  if(code==74&&!receiver()){
   if(grants.length>0&&grants[0]==0)QuickRemote.set(this,true);
   else toast("Для мини-пульта разреши уведомления в настройках Android");
  }
 }
 void settings(){
 new AlertDialog.Builder(this).setTitle("Музыкальный уголок").setItems(new String[]{
  "Bluetooth · "+(peer==null?"Выбрать FiiO":peer),"Проигрыватель · "+modes[selected],"Обновить трек","Лампа","Обучение ИК-пульта","Оформление · "+looks[deck?1:0],"Мини-пульт · "+(QuickRemote.enabled(this)?"включён":"выключен")},(d,i)->{
  if(i==0)pick();else if(i==2)send(0);else if(i==3){if(receiver())startActivity(new Intent(this,LampPanel.class));else lightMenu();}
  else if(i==4)training();else if(i==5)appearance();else if(i==6)quickSettings();
   else new AlertDialog.Builder(this).setTitle("Проигрыватель").setSingleChoiceItems(modes,selected,(a,n)->{
    selected=n;getSharedPreferences("PlayerPanel",0).edit().putInt("mode",n).apply();a.dismiss();reset();
   }).show();
  }).show();
 }
 void lightMenu(){
  String[] icons={"⏻","◀","▶","⏪︎","⏩︎"};
  String[] labels={"Питание лампы","Предыдущий режим лампы","Следующий режим лампы","Медленнее","Быстрее"};
  String[] actions={"TOGGLE","PREV","NEXT","SLOWER","FASTER"};
  LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
  panel.setPadding(dp(16),dp(8),dp(16),dp(8));
  LinearLayout row=null;
  for(int i=0;i<icons.length;i++){
   if(i==0||i==1||i==3){row=new LinearLayout(this);panel.addView(row);}
   final String action=actions[i];
   tile(row,icons[i],labels[i],0xff26423e,1,()->send(RemotePolicy.LIGHT_MANUAL,action)).setTextSize(24);
  }
  row=new LinearLayout(this);panel.addView(row);
  tile(row,"■","Остановить светомузыку",0xff573533,1,()->send(RemotePolicy.LIGHT_STOP));
  android.widget.ScrollView scroll=new android.widget.ScrollView(this);scroll.addView(panel);
  new AlertDialog.Builder(this).setTitle("Лампа на FiiO").setView(scroll).setNegativeButton("Закрыть",null)
   .setNeutralButton("Светомузыка",(menu,which)->lightEffects()).show();
 }
 void lightEffects(){
  LampRhythm.Mode[] modes=LampRhythm.Mode.values();
  String[] names=new String[modes.length];for(int i=0;i<modes.length;i++)names[i]=modes[i].label;
  new AlertDialog.Builder(this).setTitle("Эффекты светомузыки").setItems(names,(d,i)->send(RemotePolicy.LIGHT_MODE,modes[i].name())).show();
 }
 LinearLayout strip(){LinearLayout line=new LinearLayout(this);body.addView(line);return line;}
 Button tile(LinearLayout line,String text,String desc,int color,float weight,Runnable action){
  boolean powerIcon="⏻".equals(text);
  Button b=powerIcon?new LampPowerButton():text.isEmpty()?new OrderButton():new Button(this);b.setText(powerIcon?"":text);b.setTextSize(text.length()>4?14:19);b.setTextColor(powerIcon?0xffffad96:0xfff1f3f5);
  b.setContentDescription(desc);b.setTooltipText(desc);b.setAllCaps(false);b.setPadding(0,0,0,0);
  android.graphics.drawable.GradientDrawable g=new android.graphics.drawable.GradientDrawable();g.setCornerRadius(dp(deck?6:11));g.setColor(color);
  b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33ffffff),g,null));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),weight);lp.setMargins(dp(2),dp(2),dp(2),dp(2));line.addView(b,lp);
  b.setOnClickListener(v->action.run());return b;
 }
 final class LampPowerButton extends Button {
  final android.graphics.drawable.Drawable icon;
  LampPowerButton(){
   super(PlayerPanel.this);
   icon=getDrawable(getResources().getIdentifier("ir_power","drawable",getPackageName())).mutate();
  }
  @Override protected void onDraw(android.graphics.Canvas c){
   super.onDraw(c);
   int size=dp(25),x=(getWidth()-size)/2,y=(getHeight()-size)/2;
   icon.setTint(getCurrentTextColor());icon.setBounds(x,y,x+size,y+size);icon.draw(c);
  }
 }
 final class OrderButton extends Button {
  boolean random;
  final android.graphics.Paint ink=new android.graphics.Paint(1);
  OrderButton(){super(PlayerPanel.this);ink.setStrokeWidth(dp(2));ink.setStrokeCap(android.graphics.Paint.Cap.ROUND);}
  @Override protected void onDraw(android.graphics.Canvas c){
   super.onDraw(c);c.save();c.translate(getWidth()/2f,getHeight()/2f);
   ink.setColor(getCurrentTextColor());
   for(int sign:new int[]{1,-1}){
    int y=sign*dp(6),start=random?-y:y;
    c.drawLine(-dp(10),start,-dp(6),start,ink);c.drawLine(-dp(6),start,dp(5),y,ink);
    c.drawLine(dp(5),y,dp(10),y,ink);c.drawLine(dp(7),y-dp(3),dp(10),y,ink);c.drawLine(dp(7),y+dp(3),dp(10),y,ink);
   }c.restore();
  }
 }
 void favorite(String mark,String hint){star.setText(mark);star.setContentDescription(hint);star.setTooltipText(hint);star.setTextColor(star.isEnabled()||mark.equals("★")?0xffffbc70:0xff77818d);}
 public void onCreate(Bundle state){super.onCreate(state);
  deck=!receiver()&&PanelData.theme(getSharedPreferences("PlayerPanel",0).getString("appearance","vinyl"))==1;
  RemoteLayout layout=new RemoteLayout(this,!receiver(),12,6,8);
  wide=layout.wide;body=layout.left;
  adapter=getSystemService(BluetoothManager.class).getAdapter();peer=getSharedPreferences("PlayerPanel",0).getString("peer",null);
  if(!receiver()){
   selected=getSharedPreferences("PlayerPanel",0).getInt("mode",0);
   device=new TextView(this);
   int green=deck?0xff363739:0xff20403f,slate=deck?0xff363739:0xff24393c;
   if(!wide){
    LinearLayout header=strip();header.setGravity(Gravity.CENTER_VERTICAL);header.addView(logo(32));
    TextView title=text(header,"  Музыкальный уголок",17,0xfff1f3f5);title.setTypeface(null,1);title.setLayoutParams(new LinearLayout.LayoutParams(0,-2,5));
    tile(header,"⚙","Настройки",0,1,this::settings);
   }
   body=card(layout.left,true);
   LinearLayout top=strip();top.setGravity(Gravity.CENTER_VERTICAL);
   link=text(top,"",13,0xff73e0c3);link.setLayoutParams(new LinearLayout.LayoutParams(0,-2,wide?3:2));link.setPadding(dp(3),0,0,0);
   link.setOnClickListener(v->{if(peer==null)pick();else send(0);});
   source=text(top,"",12,deck?0xffe6c594:0xffa6c9c5);source.setGravity(Gravity.RIGHT);source.setLayoutParams(new LinearLayout.LayoutParams(0,-2,4));
   if(wide)tile(top,"⚙","Настройки",0,1,this::settings);
   else top.setMinimumHeight(dp(30));
   LinearLayout track=strip();track.setGravity(Gravity.CENTER_VERTICAL);   android.content.res.Configuration viewport=getResources().getConfiguration();
   int size=PanelData.sleeveDp(wide,viewport.screenWidthDp,viewport.screenHeightDp);
   sleeve=new FrameLayout(this);discView=new Record();coverView=new ImageView(this);coverView.setScaleType(ImageView.ScaleType.FIT_CENTER);
   sleeve.addView(discView,-1,-1);sleeve.addView(coverView,-1,-1);
   sleeve.setOnClickListener(v->{if(artKey.isEmpty()){toast("У трека нет обложки");return;}preferDisc=!preferDisc;updateSleeve();});
   if(deck){android.graphics.drawable.GradientDrawable screen=new android.graphics.drawable.GradientDrawable();screen.setColor(0xff151610);screen.setCornerRadius(dp(6));track.setBackground(screen);}
   else track.addView(sleeve,dp(size),dp(size));
   LinearLayout words=new LinearLayout(this);words.setOrientation(LinearLayout.VERTICAL);words.setPadding(dp(10),0,dp(6),0);track.addView(words,new LinearLayout.LayoutParams(0,-2,1));
   boolean roomy=!wide&&size>=128;
   info=text(words,"",wide?18:roomy?22:20,deck?0xffffca7c:0xfff1f3f5);info.setTypeface(null,1);
   if(roomy){info.setSingleLine(false);info.setMaxLines(2);info.setHyphenationFrequency(0);}
   by=text(words,"",roomy?16:14,deck?0xffdbbb89:0xffb5c9ca);by.setSingleLine(false);by.setMaxLines(roomy?3:2);by.setPadding(0,dp(roomy?7:4),0,0);
   if(deck)track.addView(sleeve,dp(size),dp(size));track.setMinimumHeight(dp(wide?80:100));
   track.setOnClickListener(v->new AlertDialog.Builder(this).setMessage(full).setPositiveButton("ОК",null).show());
   bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(1000);
   bar.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffffbc70));body.addView(bar,new LinearLayout.LayoutParams(-1,dp(12)));
   clock=text(body,"",12,deck?0xffd7ac74:0xffafbbc6);clock.setTypeface(android.graphics.Typeface.MONOSPACE);clock.setGravity(Gravity.CENTER);
   LinearLayout keys=strip();
   star=tile(keys,"☆","В избранное",slate,1,()->send(7));star.setEnabled(false);
   tile(keys,"⏮","Предыдущий",green,1,()->send(1));playKey=tile(keys,"▶","Играть или пауза",deck?0xffe8bc83:0xff73e0c3,1.35f,()->send(2));playKey.setTextColor(0xff12282a);
   tile(keys,"⏭","Следующий",green,1,()->send(3));tile(keys,"■","Стоп",green,1,()->send(4));
   shuffle=tile(keys,"","Вразброс / по порядку",slate,1,()->send(15));
   LinearLayout lists=strip();
   tile(lists,"Плейлисты","Плейлисты AIMP",green,1.14f,()->send(8));
   tile(lists,"Поиск","Поиск в AIMP",green,.83f,()->search("*","Все плейлисты"));
   queueKey=tile(lists,"Очередь","Очередь пульта",green,1.18f,()->send(12));queueKey.setTextSize(13);
   tile(lists,"Лампа","Режимы света на FiiO",green,.92f,this::lightMenu);
   body=layout.right;infrared();
   body=card(layout.right,true);
   LinearLayout lampKeys=strip();
   tile(lampKeys,"⏻","Питание лампы",green,1,()->send(RemotePolicy.LIGHT_MANUAL,"TOGGLE"));
   tile(lampKeys,"−","Предыдущий режим лампы",green,1,()->send(RemotePolicy.LIGHT_MANUAL,"PREV"));
   tile(lampKeys,"+","Следующий режим лампы",green,1,()->send(RemotePolicy.LIGHT_MANUAL,"NEXT"));
   tile(lampKeys,"♫","Запустить выбранную светомузыку",green,1,()->send(RemotePolicy.LIGHT_MANUAL,"RESUME"));
   tile(lampKeys,"☰","Выбрать эффект светомузыки",slate,1,this::lightEffects);
   reset();return;
  }
  label("FiiO  /  Bluetooth").setTextSize(24);
  button("Лампа",()->startActivity(new Intent(this,LampPanel.class)));
  device=label("");showPhones();
  button("Доверенные телефоны · до 5",this::pick);
  label("Отметь свои телефоны. Список можно менять без остановки приёма.").setTextColor(0xffffbc70);local=label("");
  label("Для управления медиасессиями Android требует доступ к уведомлениям. Он даёт широкий доступ. Приложение не читает содержимое уведомлений.");
  button("Настроить доступ на FiiO",()->{try{startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));}catch(Exception e){toast("Открой доступ к уведомлениям в настройках Android");}});
  button("Включить приём",this::enable);
  button("Отключить приём",()->{stopService(new Intent(this,PlayerService.class));});
 }
 void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
 boolean ready(){
  if(adapter==null){toast("Нет Bluetooth");return false;}
  if(Build.VERSION.SDK_INT>=31&&checkSelfPermission("android.permission.BLUETOOTH_CONNECT")!=0){requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT"},31);return false;}
  if(!adapter.isEnabled()){toast("Включи Bluetooth в настройках");return false;}return true;
 }
 Set<String> phones(){
  SharedPreferences prefs=getSharedPreferences("PlayerPanel",0);
  return RemotePolicy.restore(prefs.getStringSet("phones",null),peer);
 }
 void showPhones(){
  Set<String> ids=phones();StringBuilder text=new StringBuilder("Доверенные: "+ids.size()+" / "+RemotePolicy.LIMIT);
  for(String id:ids){
   String name=null;
   try{if(adapter!=null)name=adapter.getRemoteDevice(id).getName();}catch(RuntimeException ignored){}
   text.append("\n").append(name==null?id:name);
  }
  device.setText(text.toString());
 }
 void choosePhones(){
  Set<String> selectedIds=phones();List<BluetoothDevice> list=new ArrayList<>(adapter.getBondedDevices());
  if(list.isEmpty()){toast("Сначала создай пару в настройках Bluetooth");return;}
  String[] names=new String[list.size()];boolean[] checked=new boolean[list.size()];
  Set<String> bonded=new HashSet<>();
  for(int j=0;j<list.size();j++){
   BluetoothDevice d=list.get(j);String id=d.getAddress();bonded.add(id);
   names[j]=d.getName()+" · "+id;checked[j]=selectedIds.contains(id);
  }
  selectedIds.retainAll(bonded);
  new AlertDialog.Builder(this).setTitle("Доверенные телефоны · до 5")
   .setMultiChoiceItems(names,checked,(dialog,j,on)->{
    String id=list.get(j).getAddress();
    if(!on)selectedIds.remove(id);
    else if(!RemotePolicy.allow(selectedIds,id)){
     checked[j]=false;((AlertDialog)dialog).getListView().setItemChecked(j,false);toast("Можно выбрать до 5 телефонов");
    }
   }).setNegativeButton("Отмена",null).setPositiveButton("Сохранить",(d,j)->{
    getSharedPreferences("PlayerPanel",0).edit().putStringSet("phones",new HashSet<>(selectedIds)).apply();
    PlayerService.applyPhones(selectedIds);showPhones();
   }).show();
 }
 void pick(){if(!ready())return;if(receiver()){choosePhones();return;}reset();
  if(!PlayerService.status.startsWith("Приёмник выключен")&&!PlayerService.status.startsWith("Приёмник остановлен")){toast("Сначала отключи приём");return;}
  ArrayList<BluetoothDevice> devices=new ArrayList<>(adapter.getBondedDevices());String[] names=new String[devices.size()];
  if(names.length==0){toast("Сначала создай пару в настройках Bluetooth");return;}
  for(int j=0;j<names.length;j++)names[j]=devices.get(j).getName()+" · "+devices.get(j).getAddress();
  new AlertDialog.Builder(this).setTitle("Доверенное устройство").setItems(names,(d,j)->{peer=devices.get(j).getAddress();device.setText(names[j]);getSharedPreferences("PlayerPanel",0).edit().putString("peer",peer).apply();if(!receiver())reset();}).show();
 }
 void enable(){if(!ready())return;if(phones().isEmpty()){toast("Выбери телефон");return;}
  if(Build.VERSION.SDK_INT>=27&&!getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(new ComponentName(this,SessionAccess.class))){toast("Разреши доступ к уведомлениям на плеере");return;}
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0){requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},33);return;}
  if(!PlayerService.status.startsWith("Приёмник выключен")&&!PlayerService.status.startsWith("Приёмник остановлен")){toast("Сначала отключи приём");return;}
  startForegroundService(new Intent(this,PlayerService.class));
 }
 void reset(){
  generation++;PlayerService.close(current);current=null;queued=-1;waitingFavorite=null;busy=false;next=0;
  clear("");status(peer==null?"Выбери FiiO":"Подключение…",0xffffbc70);
 }
 void status(String msg,int color){link.setText("●  "+msg);link.setTextColor(color);}
 void clear(String msg){
  artKey="";coverView.setImageDrawable(null);preferDisc=false;key="";star.setEnabled(false);favorite("☆","В избранное");((OrderButton)shuffle).random=false;shuffle.invalidate();shuffle.setTextColor(0xffafbbc6);showTrack(msg);
  base=-1;duration=0;tick();
 }
 String time(long ms){return ms<0?"—:—":String.format(Locale.ROOT,"%d:%02d",ms/60000,(ms/1000)%60);}
 void tick(){
  long pos=RemotePolicy.position(base,stamp,speed,SystemClock.elapsedRealtime(),duration);
  bar.setProgress(pos<0||duration<=0?0:(int)(1000.0*pos/duration));
  clock.setText(time(pos)+"   /   "+time(duration>0?duration:-1));
 }
 void failed(String reason){
  reset();status("Нет связи",0xffff917e);clear(reason);next=SystemClock.elapsedRealtime()+6000;
 }
 void render(String reply,android.graphics.Bitmap art){
  QuickRemote.track(this,reply);
  String[] f=reply.split("\t",7);
  if(f.length!=7||!f[0].equals("S")){clear(reply);return;}
  base=Long.parseLong(f[1]);duration=Long.parseLong(f[2]);speed=Float.parseFloat(f[3]);stamp=SystemClock.elapsedRealtime();
  if(!key.equals(f[5])){artKey="";coverView.setImageDrawable(null);preferDisc=false;}
  if(art!=null){coverView.setImageBitmap(art);artKey=f[5];}
  key=f[5];showTrack(f[6]);tick();
  star.setEnabled(f[4].equals("1")&&!key.isEmpty());
  favorite(f[4].equals("2")?"★":"☆",f[4].equals("2")?"В избранном":f[4].equals("1")?"В избранное":"Избранное недоступно");
  String detail=f[6].split("\n",2)[0];boolean random=detail.contains(" · Вразброс · ");
  ((OrderButton)shuffle).random=random;shuffle.invalidate();shuffle.setTextColor(random?0xffffbc70:0xfff1f3f5);
  shuffle.setContentDescription(random?"Включить по порядку":"Переключить перемешивание");
 }
 String scope="*",scopeName="Все плейлисты",query="",queuedArg="";
 void search(String list,String name){
  EditText field=new EditText(this);field.setSingleLine(true);field.setHint("Исполнитель или трек");
  field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(100)});
  if(scope.equals(list))field.setText(query);
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle(name).setView(field).setPositiveButton("Найти",(a,i)->{
   scope=list;scopeName=name;query=field.getText().toString().replace('\t',' ').trim();page(0);
  }).setNegativeButton("Отмена",null).create();
  field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
  field.setOnEditorActionListener((v,action,e)->{if(action!=android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH)return false;
   dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();return true;});
  dialog.show();field.requestFocus();
 }
 void page(int offset){send(9,scope+"\t"+offset+"\t"+query);}
 void menu(String reply){
  String[] lines=reply.split("\n");String[] header=lines[0].split("\t");
  boolean lists=header[0].equals("P"),fifo=header[0].equals("Q");
  int count=lines.length-1,offset=0,total=count;
  if(!lists&&!fifo){if(header.length!=3){toast(reply);return;}total=Integer.parseInt(header[1]);offset=Integer.parseInt(header[2]);}
  final int start=offset;
  String[] ids=new String[count],titles=new String[count];
  for(int j=0;j<count;j++){
   String[] row=lines[j+1].split("\t",2);if(row.length!=2)return;
   ids[j]=row[0];titles[j]=row[1];
  }
  String heading=lists?"Плейлисты AIMP · "+total:fifo?"Очередь пульта · "+total:
   scopeName+(query.isEmpty()?"":" · "+query)+"\n"+(count==0?"Ничего не найдено":(offset+1)+"–"+(offset+count)+" из "+total);
  AlertDialog.Builder dlg=new AlertDialog.Builder(this).setTitle(heading);
  if(count>0)dlg.setItems(titles,(d,i)->{
   if(lists){send(PLAY_LIST,ids[i]+"\t0\t");return;}
   if(fifo){new AlertDialog.Builder(this).setTitle(titles[i]).setPositiveButton("Убрать",(a,n)->send(13,ids[i])).setNegativeButton("Назад",(a,n)->menu(reply)).show();return;}
   new AlertDialog.Builder(this).setTitle(titles[i]).setItems(new String[]{"▶  Играть сейчас (очистит очередь пульта)","＋  В конец очереди","Назад к списку"},(a,n)->{
    if(n==2)menu(reply);else send(n==0?10:11,ids[i]);
   }).show();
  });
  if(lists)dlg.setNeutralButton("Обновить",(d,i)->send(16));
  else if(fifo){
   if(count>0)dlg.setNeutralButton("Очистить",(d,i)->new AlertDialog.Builder(this).setTitle("Очистить очередь пульта?").setPositiveButton("Да",(a,n)->send(14)).setNegativeButton("Нет",null).show());
   else dlg.setMessage("Выбери песню в поиске или плейлисте и нажми «В конец очереди».");
  }else{
   dlg.setNeutralButton("Поиск",(d,i)->search(scope,scopeName));
   if(offset>0)dlg.setNegativeButton("←",(d,i)->page(Math.max(0,start-Catalog.PAGE)));
   if(offset+count<total)dlg.setPositiveButton("→",(d,i)->page(start+Catalog.PAGE));
  }
  dlg.show();
 }
 // Local two-step action: request the chosen list, then play its first token via MIR3.
 static final int PLAY_LIST=17;
 int running;
 Runnable waitingFavorite;
 void send(int cmd){send(cmd,"");}
 void notificationFavorite(String shownKey,String shownPeer,int shownMode){
  QuickKeys.FavoriteRoute route=QuickKeys.panelFavorite(shownKey,shownPeer,shownMode,key,peer,selected);
  if(route==QuickKeys.FavoriteRoute.SEND){send(7,shownKey);return;}
  if(route==QuickKeys.FavoriteRoute.DROP){toast("Трек изменился · обнови мини-пульт");return;}
  waitingFavorite=()->{
   if(QuickRemote.enabled(this)&&QuickKeys.resolveFavorite(shownKey,shownPeer,shownMode,key,peer,selected,star.isEnabled())==QuickKeys.FavoriteRoute.SEND)send(7,shownKey);
   else toast("Трек изменился или уже в избранном");
  };
  next=0;if(!busy)send(0);
 }
 void send(int cmd,String arg){
  if(!visible)return;
  if(peer==null){toast("Выбери FiiO");return;}
  String wireArg=cmd==7&&arg.isEmpty()?key:arg;
  if(cmd==7&&(wireArg.isEmpty()||!key.equals(wireArg))){toast("Трек изменился");return;}
  if(busy){
   if(cmd!=0){if(running==0&&queued<0){queued=cmd;queuedArg=wireArg;}else toast("Дождись ответа");}
   return;
  }
  if(adapter==null||(Build.VERSION.SDK_INT>=31&&checkSelfPermission("android.permission.BLUETOOTH_CONNECT")!=0)){
   failed("Разреши доступ через выбор устройства");return;
  }
  boolean fresh=current==null;
  if(fresh&&QuickRemote.ownsTransport()){if(cmd!=0)toast("Дождись ответа FiiO");return;}
  try{
   if(!adapter.isEnabled()){failed("Включи Bluetooth");return;}
   BluetoothDevice remote=adapter.getRemoteDevice(peer);
   if(remote.getBondState()!=BluetoothDevice.BOND_BONDED){failed("Нет сопряжения");return;}
   if(fresh){status("Подключение…",0xffffbc70);current=remote.createRfcommSocketToServiceRecord(RemotePolicy.SERVICE);}
  }catch(Exception e){failed("Bluetooth недоступен");return;}
  int dest=selected,epoch=generation;String cached=artKey;
  busy=true;running=cmd;if(cmd==7)star.setEnabled(false);
  BluetoothSocket socket=current;Runnable timeout=()->PlayerService.close(socket);ui.postDelayed(timeout,7000);
  new Thread(()->{
   String result;android.graphics.Bitmap received=null;
   try{
    if(fresh)socket.connect();
    DataOutputStream out=new DataOutputStream(socket.getOutputStream());
    out.writeInt(RemotePolicy.ART_MAGIC);out.writeByte(dest);out.writeByte(cmd==PLAY_LIST?9:cmd);
    if(cmd==0)out.writeUTF(cached);else if(cmd>=7)out.writeUTF(wireArg);out.flush();
    DataInputStream in=new DataInputStream(socket.getInputStream());result=in.readUTF();
    if(cmd==0)received=decode(RemotePolicy.readArt(in));
   }catch(Exception e){result=null;}
   android.graphics.Bitmap art=received;String reply=result;ui.post(()->{
    ui.removeCallbacks(timeout);if(epoch!=generation)return;
    busy=false;
    if(reply==null){
     if(RemotePolicy.lightCommand(cmd)){
      failed("Нет подтверждения команды света");
      if(visible)new AlertDialog.Builder(this).setTitle("Нет подтверждения команды света")
       .setMessage("Проверь связь и включён ли приём на FiiO. Если сборка без управления лампой, сначала обнови MusicIR на FiiO. Перед повтором проверь состояние лампы: команда могла дойти без ответа.")
       .setPositiveButton("Понятно",null).show();
     }else failed("Проверь приёмник на FiiO");
     return;
    }
    status("FiiO · На связи",0xff75deb2);
    next=SystemClock.elapsedRealtime()+(cmd==0?3000:350);
    int pending=queued;queued=-1;
    if(cmd==PLAY_LIST){
     String first=Catalog.first(reply);
     if(first==null)toast(reply.startsWith("L\t")?"Плейлист пуст":reply);
     else send(10,first);
     return;
    }
    if(cmd!=0){
     if(reply.equals("P")||reply.equals("Q")||reply.startsWith("P\n")||reply.startsWith("Q\n")||reply.startsWith("L\t")){
      try{menu(reply);}catch(NumberFormatException ex){toast("Ошибка списка");}
     }else if(RemotePolicy.needsLightConsent(cmd,reply)&&visible){
      new AlertDialog.Builder(this).setTitle("Светомузыка ещё не запущена")
       .setMessage("Эффект выбран. На FiiO открой «Лампа» → «Запустить выбранный» и нажми «Начать». Пока сеанс открыт, эффекты можно менять с телефона.")
       .setPositiveButton("Понятно",null).show();
     }else toast(reply);
     if(cmd<=4||cmd==10)star.setEnabled(false);return;
    }
    try{render(reply,art);}catch(NumberFormatException e){failed("Ошибка данных");return;}
    Runnable favoriteAfterStatus=waitingFavorite;waitingFavorite=null;
    if(favoriteAfterStatus!=null){
     if(pending<0){favoriteAfterStatus.run();return;}
     toast("Выполняется другая команда · повтори ☆");
    }
    if(pending==7&&(!key.equals(queuedArg)||!star.isEnabled()))toast("Трек изменился или уже в избранном");
    else if(pending>0)send(pending,queuedArg);
   });
  },"MusicIR request").start();
 }
 static PlayerPanel activePanel;
 protected void onResume(){super.onResume();visible=true;
  if(!receiver()){
   activePanel=this;
   if(QuickRemote.enabled(this))QuickRemote.start(this);
   else if(!QuickRemote.prefs(this).getBoolean("quickOffered",false)){
    QuickRemote.prefs(this).edit().putBoolean("quickOffered",true).apply();quickSettings();
   }
  }
  refresh.run();
 }
 protected void onPause(){if(activePanel==this)activePanel=null;visible=false;ui.removeCallbacks(refresh);if(!receiver())reset();super.onPause();}
}
