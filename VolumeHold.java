package local.music.irtest;
final class VolumeHold {
 private int left;
 boolean start(String key){left="up".equals(key)?8:"down".equals(key)?24:0;return left>0;}
 boolean take(){if(left<=0)return false;left--;return true;}
 void stop(){left=0;}
}
