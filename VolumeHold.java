package local.music.irtest;
// Single taps: guard the emitter briefly, and debounce each toggle separately.
final class IrGate {
 private long available;
 private final java.util.Map<String,Long> deadlines=new java.util.HashMap<>();
 long waitMs(String key,long now){
  long remaining=Math.max(available,deadlines.getOrDefault(key,0L))-now;
  if(remaining>0)return remaining;
  available=now+150;
  deadlines.put(key,now+(key.equals("power")?1200:350));
  return 0;
 }
}
final class VolumeHold {
 private int left;
 boolean start(String key){left="up".equals(key)?8:"down".equals(key)?24:0;return left>0;}
 boolean take(){if(left<=0)return false;left--;return true;}
 void stop(){left=0;}
}
