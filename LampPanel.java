package local.music.irtest;

import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothDevice;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

/** Lamp control screen: scan, connect, static color, music pulse. */
public class LampPanel extends Activity {
  LampBle lamp=LampBle.get();
  TextView status;LinearLayout list;
  static final int[][] PRESETS={{255,64,32},{64,120,255},{120,255,80},{255,220,120},{180,80,255},{255,255,255}};

  LinearLayout row(LinearLayout parent){
    LinearLayout r=new LinearLayout(this);r.setOrientation(LinearLayout.HORIZONTAL);
    parent.addView(r,new LinearLayout.LayoutParams(-1,-2));return r;
  }
  TextView text(LinearLayout p,String s,float size,int color){
    TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(dp(8),dp(6),dp(8),dp(6));
    p.addView(t,new LinearLayout.LayoutParams(-2,-2));return t;
  }
  Button button(LinearLayout p,String s,Runnable r){
    Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(0xfff1f3f5);
    android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setCornerRadius(dp(10));bg.setColor(0xff24393c);
    b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33ffffff),bg,null));
    b.setOnClickListener(v->r.run());LinearLayout.LayoutParams lp=(p.getOrientation()==LinearLayout.HORIZONTAL ? new LinearLayout.LayoutParams(0,dp(48),1) : new LinearLayout.LayoutParams(-1,dp(48)));lp.setMargins(0,dp(2),0,dp(2));p.addView(b,lp);return b;
  }
  int dp(int v){return (int)(v*getResources().getDisplayMetrics().density);}

  @Override public void onCreate(Bundle s){super.onCreate(s);lamp.restoreDevice(this);
    LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff121921);
    root.setPadding(dp(12),dp(24),dp(12),dp(12));setContentView(root);
    LinearLayout head=row(root);
    TextView title=text(head,"Лампа",20,0xfff1f3f5);title.setTypeface(null,1);
    LinearLayout.LayoutParams tp=(LinearLayout.LayoutParams)title.getLayoutParams();tp.width=0;tp.weight=1;
    button(head,"Закрыть",this::finish);
    status=text(root,"",13,0xff73e0c3);
    LinearLayout buttons=row(root);
    button(buttons,"Поиск",()->{lamp.listener=this::refresh;lamp.scan(this);refresh();});
    button(buttons,lamp.connected?"Отключить":"Подключить",()->{
      if(lamp.connected)lamp.disconnect();
      else if(lamp.device!=null)lamp.connect(this,lamp.device);
      else toast("Сначала найди лампу");
      refresh();
    });
    button(buttons,"Тесты",()->{
      String[] options={"Три зоны","Радуга · 65","Та же радуга · 20","Зелёные переливы (тест)","Ледяная волна (тест)"};
      new AlertDialog.Builder(this).setTitle("Диагностика лампы").setItems(options,(dialog,i)->{
        if(i==0)lamp.testSegments();else lamp.testNativeScene(i==2?20:65,i<3?0:i-2);
      }).show();
    });
    text(root,"Найденные:",14,0xffe6c594);
    android.widget.ScrollView results=new android.widget.ScrollView(this);
    root.addView(results,new LinearLayout.LayoutParams(-1,0,1));
    list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);results.addView(list);
    text(root,"Цвет (без музыки):",14,0xffe6c594);
    LinearLayout colors=row(root);
    for(int[] c:PRESETS)button(colors,"●",()->{lamp.stopMusic();lamp.baseColor=c;if(lamp.connected)lamp.setColor(this,c[0],c[1],c[2]);})
      .setTextColor(Color.rgb(c[0],c[1],c[2]));
    button(colors,"Свой",()->{
      EditText e=new EditText(this);e.setHint("RRGGBB, например FF8844");
      new AlertDialog.Builder(this).setTitle("Цвет лампы").setView(e).setPositiveButton("ОК",(d,i)->{
        try{int v=Integer.parseInt(e.getText().toString().trim(),16);
          lamp.stopMusic();lamp.baseColor=new int[]{Color.red(v),Color.green(v),Color.blue(v)};
          if(lamp.connected)lamp.setColor(this,Color.red(v),Color.green(v),Color.blue(v));
        }catch(NumberFormatException x){toast("Нужны 6 hex-символов");}
      }).setNegativeButton("Отмена",null).show();
    });
    text(root,"Музыка:",14,0xffe6c594);
    LinearLayout music=row(root);
    button(music,"Режимы света",this::pickRhythm);
    button(music,"Запустить выбранный",this::startSelected);
    button(music,"Стоп",lamp::clearAndStopMusic);
    LinearLayout power=row(root);
    button(power,"Включить",()->lamp.setPower(this,true));
    button(power,"Выключить",()->{lamp.stopMusic();lamp.setPower(this,false);});
    lamp.listener=this::refresh;refresh();
  }
  void refresh(){runOnUiThread(()->{
    status.setText(lamp.describe());
    list.removeAllViews();
    List<BluetoothDevice> copy;
    synchronized(lamp.scanResults){copy=new ArrayList<>(lamp.scanResults);}
    for(BluetoothDevice d:copy)button(list,lamp.safeName(d)+" · "+lamp.beacons(d.getAddress()),()->{
      lamp.device=d;lamp.connect(this,d);refresh();
    });
  });}
  @Override protected void onStop(){super.onStop();lamp.listener=null;lamp.stopScan();}
  @Override protected void onStart(){super.onStart();lamp.listener=this::refresh;refresh();}
  private void pickRhythm(){
    if(lamp.device==null){toast("Сначала выбери свою лампу");return;}
    if(android.os.Build.VERSION.SDK_INT<29){toast("Для звука AIMP нужен Android 10");return;}
    LampRhythm.Mode[] modes=java.util.Arrays.stream(LampRhythm.Mode.values())
        .filter(lamp::supportsRhythm).toArray(LampRhythm.Mode[]::new);
    String[] labels=new String[modes.length];for(int i=0;i<modes.length;i++)labels[i]=modes[i].label;
    int selected=java.util.Arrays.asList(modes).indexOf(lamp.rhythmMode(this));
    new AlertDialog.Builder(this).setTitle("Светомузыка из AIMP").setSingleChoiceItems(labels,selected,(d,i)->{
      d.dismiss();
      if(!lamp.supportsRhythm(modes[i])){toast("Режим недоступен для этой лампы");return;}
      lamp.setRhythmMode(this,modes[i]);
      if(LampCapture.isRunning()){lamp.status="AIMP · "+modes[i].label;lamp.fire();return;}
      startSelected();
    }).setNegativeButton("Отмена",null).show();
  }
  private void startSelected(){
    LampRhythm.Mode mode=lamp.rhythmMode(this);
    if(lamp.connected&&!lamp.supportsRhythm(mode)){toast("Режим недоступен для этой лампы");return;}
    if(LampCapture.resumeMusic()){toast("Светомузыка: "+mode.label);return;}
    if(lamp.device==null){toast("Сначала выбери свою лампу");return;}
    if(android.os.Build.VERSION.SDK_INT<29){toast("Для звука AIMP нужен Android 10");return;}
    if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=0)
      requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},82);
    else askCapture();
  }
  private int captureTicket;
  private void askCapture(){
    captureTicket=LampCapture.request();
    if(captureTicket==0){toast("Дождись завершения сеанса");return;}
    toast("Одно разрешение до Стоп или выключения");
    android.media.projection.MediaProjectionManager m=getSystemService(android.media.projection.MediaProjectionManager.class);
    try{startActivityForResult(m.createScreenCaptureIntent(),83);}catch(RuntimeException e){toast("Системное разрешение захвата недоступно");}
  }
  @Override protected void onActivityResult(int request,int result,android.content.Intent data){
    super.onActivityResult(request,result,data);
    if(request!=83)return;
    int ticket=captureTicket;captureTicket=0;
    if(ticket!=0&&result==RESULT_OK&&data!=null&&lamp.device!=null)
      startForegroundService(new android.content.Intent(this,LampCapture.class).putExtra(LampCapture.CONSENT,data).putExtra(LampCapture.TICKET,ticket));
  }
  void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
  @Override public void onRequestPermissionsResult(int code,String[] n,int[] g){
    super.onRequestPermissionsResult(code,n,g);
    if(code==81&&g.length>0&&java.util.Arrays.stream(g).allMatch(v->v==0)){lamp.scan(this);}
    else if(code==82&&g.length>0&&g[0]==0)askCapture();
    else if(code==81||code==82)toast("Без разрешений лампа и пульс не работают");
  }
}