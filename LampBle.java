package local.music.irtest;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/** BLE lamp control (Happy Lighting-style) with optional mic-driven beat mode. */
public final class LampBle {
  public interface Listener { void changed(); }

  private static final LampBle INSTANCE=new LampBle();
  public static LampBle get(){return INSTANCE;}

  public volatile BluetoothDevice device;      // last selected (may be disconnected)
  public volatile BluetoothGatt gatt;
  public volatile boolean connected;
  public volatile int[] baseColor;             // null = energy hue sweep
  public volatile String status="нет подключения";
  public volatile Listener listener;
  private volatile boolean zengge;
  private int sequence;
  private int barHeight=-1;
  private final android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
  private android.bluetooth.le.BluetoothLeScanner scanner;
  private ScanCallback scanCallback;
  private final Runnable scanTimeout=this::stopScan;
  private static final UUID CCC=UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
  private final java.util.Map<String,String> labels=new java.util.concurrent.ConcurrentHashMap<>();
  volatile boolean scanActive;

  private final Deque<byte[]> queue=new ArrayDeque<>();
  private volatile boolean writing;

  // ---- scanning -----------------------------------------------------------
  @SuppressLint("MissingPermission")
  public void scan(Activity a){scan0(a);}
public void scan0(Activity a){
    String[] permissions=Build.VERSION.SDK_INT>=31
        ?new String[]{Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT}
        :new String[]{Manifest.permission.ACCESS_FINE_LOCATION};
    for(String permission:permissions)if(!has(a,permission)){a.requestPermissions(permissions,81);return;}
    stopScan();
    synchronized(scanResults){scanResults.clear();}
    counts.clear(); labels.clear();
    BluetoothAdapter ad=adapter(a);
    if(ad==null||!ad.isEnabled()){status="Bluetooth выключен";fire();return;}
    scanner=ad.getBluetoothLeScanner();
    if(scanner==null){status="Сканер недоступен";fire();return;}
    scanActive=true;status="Поиск…";fire();
    scanCallback=new ScanCallback(){
      @Override public void onScanResult(int type,ScanResult r){
        if(scanCallback!=this)return;
        String name=r.getScanRecord()==null?null:r.getScanRecord().getDeviceName();
        if(name==null)name=r.getDevice().getName();
        if(name!=null&&(name.startsWith("IOTWF")||name.startsWith("IOTB")||name.startsWith("LEDnetWF")||name.startsWith("ELK")||name.startsWith("Triones"))){
          labels.put(r.getDevice().getAddress(),name);found(r.getDevice());
        }
      }
      @Override public void onScanFailed(int code){if(scanCallback==this){stopScan();status="Поиск не удался: "+code;fire();}}
    };
    try{
      scanner.startScan(null,new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),scanCallback);
      handler.postDelayed(scanTimeout,15000);
    }catch(SecurityException ex){stopScan();status="Нет доступа к Bluetooth";fire();}
  }
  @SuppressLint("MissingPermission")
  public void stopScan(){
    handler.removeCallbacks(scanTimeout);
    if(!scanActive)return;
    scanActive=false; ScanCallback cb=scanCallback;scanCallback=null;
    try{if(scanner!=null&&cb!=null)scanner.stopScan(cb);}catch(SecurityException ignored){}
    scanner=null;
    synchronized(scanResults){status=connected?"подключено":scanResults.isEmpty()?"не найдено":"Найдено: "+scanResults.size();}
    fire();
  }
  BluetoothAdapter adapter(Context c){BluetoothManager m=(BluetoothManager)(c==null?null:c.getSystemService(Context.BLUETOOTH_SERVICE));return m==null?null:m.getAdapter();}

  private void found(BluetoothDevice d){
    String addr=d.getAddress();counts.merge(addr,1,Integer::sum);
    synchronized(scanResults){
      for(BluetoothDevice x:scanResults)if(x.getAddress().equals(addr))return;
      scanResults.add(d);status="Найдено: "+scanResults.size();
    }
    fire();
  }
  public final java.util.Map<String,Integer> counts=new java.util.concurrent.ConcurrentHashMap<>();
  public int beacons(String mac){return counts.getOrDefault(mac,0);}
  public final List<BluetoothDevice> scanResults=new ArrayList<>();

  // ---- connection ---------------------------------------------------------
  @SuppressLint("MissingPermission")
  public synchronized void connect(Context c,BluetoothDevice d){
    Context app=c.getApplicationContext();
    stopScan();closeLink();device=d;status="Подключение…";fire();
    try{gatt=d.connectGatt(c.getApplicationContext(),false,new BluetoothGattCallback(){
      @Override public void onConnectionStateChange(BluetoothGatt g,int st,int state){handler.post(()->{
        if(gatt!=g)return;
        android.util.Log.i("LampBle","GATT state="+state+" status="+st);
        if(st!=BluetoothGatt.GATT_SUCCESS||state!=BluetoothProfile.STATE_CONNECTED||!g.discoverServices())fail(g,"Bluetooth не подключился: "+st);
        else{status="Проверка сервисов…";fire();}
      });}
      @Override public void onServicesDiscovered(BluetoothGatt g,int st){handler.post(()->{
        if(gatt!=g)return;
        android.util.Log.i("LampBle","GATT services "+g.getServices().size()+" status="+st);
        if(st!=BluetoothGatt.GATT_SUCCESS){fail(g,"Ошибка сервисов: "+st);return;}
        BluetoothGattService svc=g.getService(UUID.fromString(LampProtocol.ZENGGE_SERVICE));
        BluetoothGattCharacteristic out=svc==null?null:svc.getCharacteristic(UUID.fromString(LampProtocol.ZENGGE_WRITE));
        zengge=out!=null&&(out.getProperties()&BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)!=0;
        if(!zengge){
          writeTarget=characteristic(g,LampProtocol.SERVICE,LampProtocol.WRITE);
          if(writeTarget==null){fail(g,"Сервис лампы не найден");return;}
          ready(g,app);return;
        }
        writeTarget=out;out.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE);
        if(!g.requestMtu(64))fail(g,"Не удалось запросить MTU");
      });}
      @Override public void onMtuChanged(BluetoothGatt g,int mtu,int st){handler.post(()->{
        if(gatt!=g||!zengge||connected)return;
        if(st!=BluetoothGatt.GATT_SUCCESS||mtu<24){fail(g,"MTU недостаточен: "+mtu);return;}
        BluetoothGattCharacteristic in=characteristic(g,LampProtocol.ZENGGE_SERVICE,LampProtocol.ZENGGE_NOTIFY);
        BluetoothGattDescriptor desc=in==null?null:in.getDescriptor(CCC);
        if(desc==null||(in.getProperties()&BluetoothGattCharacteristic.PROPERTY_NOTIFY)==0
            ||!g.setCharacteristicNotification(in,true)){
          fail(g,"FF02 недоступен");return;
        }
        LampBle.this.mtu=mtu;
        desc.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
        if(!g.writeDescriptor(desc))fail(g,"Не удалось подписаться на FF02");
      });}
      @Override public void onDescriptorWrite(BluetoothGatt g,BluetoothGattDescriptor desc,int st){handler.post(()->{
        if(gatt!=g||!zengge||!CCC.equals(desc.getUuid())
            ||!UUID.fromString(LampProtocol.ZENGGE_NOTIFY).equals(desc.getCharacteristic().getUuid()))return;
        if(st==BluetoothGatt.GATT_SUCCESS)probeCapability(g,app);else fail(g,"Ошибка подписки: "+st);
      });}
      @Override public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic ch){
        byte[] bytes=ch.getValue();
        if(bytes!=null&&UUID.fromString(LampProtocol.ZENGGE_NOTIFY).equals(ch.getUuid())){
          byte[] snapshot=bytes.clone();handler.post(()->capabilityReply(g,app,snapshot));
        }
      }
      @Override public void onCharacteristicWrite(BluetoothGatt g,BluetoothGattCharacteristic ch,int st){handler.post(()->{
        synchronized(LampBle.this){if(gatt!=g||!writing||writeTarget!=ch)return;writing=false;
          handler.removeCallbacks(writeTimeout);
          Boolean completed=inFlightPower;inFlightPower=null;
          if(completed!=null&&st==BluetoothGatt.GATT_SUCCESS)
            app.getSharedPreferences("lamp",0).edit().putBoolean(powerKey(),completed).apply();
          if(st!=BluetoothGatt.GATT_SUCCESS){writeRejected(g,"Ошибка записи: "+st);return;}
          if(capabilityReply!=null&&spatial){ready(g,app);return;}pump(g);}
      });}
    },BluetoothDevice.TRANSPORT_LE);}catch(SecurityException ex){status="Нет доступа к Bluetooth";fire();return;}
    BluetoothGatt attempt=gatt;
    if(attempt==null){status="Bluetooth не подключился";fire();return;}
    handler.postDelayed(()->{if(gatt==attempt&&!connected)fail(attempt,"Тайм-аут Bluetooth");},12000);
  }
  private BluetoothGattCharacteristic writeTarget;
  private BluetoothGattCharacteristic characteristic(BluetoothGatt g,String service,String uuid){
    BluetoothGattService s=g.getService(UUID.fromString(service));return s==null?null:s.getCharacteristic(UUID.fromString(uuid));
  }
  private synchronized void ready(BluetoothGatt g,Context app){
    if(gatt!=g)return;capabilityReply=null;probeContext=null;connected=true;status=zengge?"Zengge · подключено":"подключено";
    if(!supportsRhythm(rhythmMode(app)))status+=" · выбранный режим недоступен";
    app.getSharedPreferences("lamp",0).edit().putString("confirmed_mac",g.getDevice().getAddress()).apply();
    android.util.Log.i("LampBle","Ready "+(zengge?"FFFF/FF01/FF02":"FA00/FA02"));fire();
  }
  private synchronized void fail(BluetoothGatt g,String error){
    if(gatt!=g)return;closeLink();status=error;fire();
  }
  @SuppressLint("MissingPermission")
  public synchronized void disconnect(){
    stopMusic();closeLink();status="нет подключения";fire();
  }
  @SuppressLint("MissingPermission")
  private void closeLink(){
    handler.removeCallbacks(writeTimeout);
    BluetoothGatt old=gatt;gatt=null;connected=false;zengge=false;writeTarget=null;
    sequence=0;mtu=0;spatial=false;capabilityReply=null;probeContext=null;
    clearQueued();inFlightPower=null;writing=false;barHeight=-1;nativeScene=false;
    if(old!=null){try{old.disconnect();}finally{old.close();}}
  }
  private byte[] queuedPower;
  private final Runnable writeTimeout=()->{synchronized(this){if(writing&&gatt!=null)fail(gatt,"Тайм-аут записи Bluetooth");}};
  private Boolean queuedPowerValue,inFlightPower;
  private void clearQueued(){queue.clear();queuedPower=null;queuedPowerValue=null;}
  private void enqueuePower(boolean on){
    queuedPower=zengge?LampProtocol.zenggePower(sequence++,on):LampProtocol.power(on);
    queuedPowerValue=on;queue.add(queuedPower);
  }
  private synchronized void send(byte[] packet){
    if(!connected||gatt==null)return;
    barHeight=-1;nativeScene=false;queue.clear();
    if(queuedPower!=null)queue.add(queuedPower);
    queue.add(packet);pump(gatt);
  }
  @SuppressLint("MissingPermission")
  private synchronized void pump(BluetoothGatt g){
    if(gatt!=g||writing||writeTarget==null)return;
    byte[] p=queue.poll();if(p==null)return;
    inFlightPower=null;
    if(p==queuedPower){inFlightPower=queuedPowerValue;queuedPower=null;queuedPowerValue=null;}
    writeTarget.setValue(p);writing=g.writeCharacteristic(writeTarget);
    if(!writing)writeRejected(g,"Bluetooth отклонил запись");
    else handler.postDelayed(writeTimeout,3000);
  }
  public synchronized void setColor(Context c,int r,int g,int b){if(connected)send(zengge?LampProtocol.zenggeColor(sequence++,r,g,b):LampProtocol.color(r,g,b));}
  private String powerKey(){return "last_power_"+device.getAddress();}
  public synchronized void setPower(Context c,boolean on){
    if(!connected)return;
    clearQueued();barHeight=-1;nativeScene=false;enqueuePower(on);pump(gatt);
  }

  boolean supportsBar(){return connected&&spatial;}
  boolean supportsRhythm(LampRhythm.Mode mode){return !mode.spatial()||supportsBar();}
  synchronized boolean renderBar(int height){return renderSpatial(height,false);}
  synchronized boolean renderMarker(int position){return renderSpatial(position,true);}
  private boolean renderSpatial(int value,boolean marker){
    int key=marker?value+101:value;
    if(!connected||!zengge||gatt==null||!supportsBar()||writing||!queue.isEmpty()||key==barHeight)return false;
    byte[][] packets=marker?LampSegments.marker(sequence,value):LampSegments.bar(sequence,LampSegments.SPATIAL_LEDS,value);
    sequence+=packets.length;
    for(byte[] packet:packets)queue.addLast(packet);
    barHeight=key;nativeScene=false;pump(gatt);return true;
  }
  private boolean nativeScene;
  private int sceneSpeed=65,activeScene;
  private static final String[] SCENE_NAMES={"Радуга","Зелёные переливы","Ледяная волна"};
  synchronized String manualLight(Context context,String action){
    if(!RemotePolicy.lampRequest(RemotePolicy.LIGHT_MANUAL,action))return "Неизвестная команда лампы";
    restoreDevice(context);
    if("TOGGLE".equals(action)){
      boolean lastOn=device!=null&&context.getSharedPreferences("lamp",0).getBoolean(powerKey(),false);
      action=RemotePolicy.powerAction(action,lastOn,LampCapture.isRunning());
      if(RemotePolicy.deferPower(action,queuedPower!=null||inFlightPower!=null))return "Подожди ответа Bluetooth";
    }
    if("OFF".equals(action)){
      stopMusic();segmentTest++;nativeScene=false;
    }
    if(!connected){
      if("OFF".equals(action))return "Светомузыка остановлена · лампа не подключена";
      if(device==null)return "Сначала выбери лампу на FiiO";
      if(gatt==null)connect(context,device);
      return "Подключаю лампу · повтори команду через несколько секунд";
    }
    if("ON".equals(action)||"OFF".equals(action)){
      boolean on="ON".equals(action);
      boolean resumeScene=nativeScene;
      setPower(context,on);
      if(on&&connected)nativeScene=resumeScene;
      android.util.Log.i("LampBle","Remote lamp power queued: "+action);
      return connected?(on?"Лампа · команда включения отправлена":"Лампа · команда выключения отправлена"):"Ошибка Bluetooth лампы";
    }
    if(!zengge||!supportsBar())return "Режим недоступен для этой лампы";
    boolean step="PREV".equals(action)||"NEXT".equals(action);
    boolean select="RAINBOW".equals(action)||step;
    boolean sceneLive=nativeScene&&!LampCapture.isRunning();
    if(!select&&!sceneLive)return "Сначала выбери режим лампы";
    int scene=step?RemotePolicy.stepScene(sceneLive?activeScene:-1,"NEXT".equals(action)):select?0:activeScene;
    String name=SCENE_NAMES[scene];
    int speed=select?sceneSpeed:Math.max(1,Math.min(100,sceneSpeed+("FASTER".equals(action)?15:-15)));
    if(!select&&speed==sceneSpeed)return name+" · предел скорости: "+speed;
    LampCapture.nativeScene();segmentTest++;
    barHeight=-1;
    boolean keepOn=Boolean.TRUE.equals(queuedPowerValue);
    clearQueued();
    if((select&&!sceneLive)||keepOn)enqueuePower(true);
    queue.add(LampSegments.diagnosticScene(sequence++,speed,scene));pump(gatt);
    if(!connected)return "Ошибка Bluetooth лампы";
    sceneSpeed=speed;activeScene=scene;nativeScene=true;
    android.util.Log.i("LampBle","Remote lamp scene queued: "+action+" scene="+scene+" speed="+speed);
    return name+" · скорость "+speed+" · команда отправлена";
  }
  private int segmentTest;
  private int mtu;
  private volatile boolean spatial;
  private LampSegments.Reply capabilityReply;
  private Context probeContext;
  private void writeRejected(BluetoothGatt link,String error){
    if(capabilityReply==null){fail(link,error);return;}
    // An optional capability query must not take basic power/color down with it.
    spatial=false;clearQueued();ready(link,probeContext);
  }
  private synchronized void probeCapability(BluetoothGatt link,Context app){
    if(gatt!=link||connected||capabilityReply!=null)return;
    if(mtu<LampSegments.SPATIAL_MTU){ready(link,app);return;}
    status="Проверка возможностей лампы…";fire();
    probeContext=app;capabilityReply=new LampSegments.Reply();
    queryCapability(link,true);
    handler.postDelayed(()->queryCapability(link,false),2300);
    handler.postDelayed(()->finishCapabilityProbe(link,app),5100);
  }
  private synchronized void finishCapabilityProbe(BluetoothGatt link,Context app){
    if(gatt!=link||capabilityReply==null)return;
    if(writing){handler.postDelayed(()->finishCapabilityProbe(link,app),250);return;}
    ready(link,app);
  }
  private synchronized void queryCapability(BluetoothGatt link,boolean v7){
    if(gatt!=link||capabilityReply==null||writing||spatial)return;
    queue.add(LampSegments.query(sequence++,v7));pump(link);
  }
  private synchronized void capabilityReply(BluetoothGatt link,Context app,byte[] reply){
    if(gatt!=link||capabilityReply==null)return;
    if(LampSegments.supportsSpatial(mtu,capabilityReply.accept(reply))){
      spatial=true;if(!writing)ready(link,app);
    }
  }
  synchronized void testNativeScene(int speed,int scene){
    if(!supportsBar()){
      status="Тест: нужна подключённая лампа с подтверждёнными 90 диодами";fire();return;
    }
    stopMusic();segmentTest++;
    byte[] frame=LampSegments.diagnosticScene(sequence++,speed,scene);
    send(frame);
    android.util.Log.i("LampBle","Native scene queued: E1 01 scene="+scene+" speed="+speed+" bytes="+frame.length);
    status="Тест сцены: скорость "+speed+" · команда отправлена";fire();
  }
  public synchronized void testSegments(){
    BluetoothGatt link=gatt;
    if(!supportsBar()||link==null){
      status="Тест: нужна подключённая лампа с подтверждёнными 90 диодами";fire();return;
    }
    stopMusic();final int attempt=++segmentTest;
    status="Тест зон…";fire();
    final int[] hues={120,LampSegments.WARM_ORANGE,0};
    for(int i=0;i<3;i++){
      final int zone=i;
      handler.postDelayed(()->paintZone(link,attempt,LampSegments.SPATIAL_LEDS,zone,hues[zone]),200L*(i+1));
    }
  }
  private synchronized void paintZone(BluetoothGatt link,int attempt,int count,int zone,int hue){
    if(gatt!=link||segmentTest!=attempt)return;
    send(LampSegments.paint(sequence++,count,count*zone/3,count*(zone+1)/3,hue));
    android.util.Log.i("LampBle","Zone frame "+(zone+1)+"/3 LEDs="+count);
    if(zone==2&&gatt==link){status="Тест зон: команды отправлены";fire();}
  }

  // ---- music mode ---------------------------------------------------------
  @SuppressLint("MissingPermission")
  void restoreDevice(Context context){
    if(device!=null)return;
    String address=context.getSharedPreferences("lamp",0).getString("confirmed_mac",null);
    BluetoothAdapter adapter=adapter(context);
    if(adapter!=null&&address!=null&&BluetoothAdapter.checkBluetoothAddress(address)){
      try{device=adapter.getRemoteDevice(address);}catch(SecurityException ignored){}
    }
  }
  LampRhythm.Mode rhythmMode(Context context){
    try{return LampRhythm.Mode.fromPreference(context.getSharedPreferences("lamp",0).getString("rhythm_mode",null));}
    catch(ClassCastException invalid){return LampRhythm.Mode.FLOW;}
  }
  void setRhythmMode(Context context,LampRhythm.Mode mode){
    context.getSharedPreferences("lamp",0).edit().putString("rhythm_mode",mode.name()).apply();
  }
  public synchronized void stopMusic(){LampCapture.halt();}
  synchronized void clearAndStopMusic(){
    stopMusic();
    segmentTest++;clearQueued();
    if(connected){
      if(supportsBar())send(LampSegments.bar(sequence++,LampSegments.SPATIAL_LEDS,0)[0]);
      else {barHeight=-1;nativeScene=false;enqueuePower(false);pump(gatt);}
    }
  }

  void fire(){Listener l=listener;if(l!=null)l.changed();}
  static boolean checkLocationOff(Context c){try{android.location.LocationManager lm=(android.location.LocationManager)c.getSystemService(Context.LOCATION_SERVICE);return !lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)&&!lm.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER);}catch(Throwable t){return false;}}
static boolean has(Context a,String p){return Build.VERSION.SDK_INT<23||a.checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED;}
  public static boolean hasAll(Activity a){
    return Build.VERSION.SDK_INT<31||(a.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)==PackageManager.PERMISSION_GRANTED&&a.checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED);
  }
  public String describe(){return (device==null?"Лампа":safeName(device))+" · "+status;}
  public String safeName(BluetoothDevice d){String label=labels.get(d.getAddress());if(label!=null)return label;String n;try{n=d.getName();}catch(SecurityException e){return "устройство";}return n==null?"устройство":n;}
}