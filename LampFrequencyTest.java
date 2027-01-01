package local.music.irtest;

public final class LampFrequencyTest {
  static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
  public static void main(String[] args){
    LampFrequency f=new LampFrequency();
    int low=f.position(LampRhythmTest.tone(80,14000));
    int mid=f.position(LampRhythmTest.tone(900,14000));
    int high=f.position(LampRhythmTest.tone(6500,14000));
    check(low<20&&mid>=30&&mid<65&&high>75,"low/mid/high: "+low+"/"+mid+"/"+high);
    check(Math.abs(mid-f.position(LampRhythmTest.tone(900,3600)))<=1,"volume does not move pitch marker");
    check(f.position(new short[3840])==-1,"silence");
    for(int position:new int[]{-1,0,45,89}){
      byte[][] packets=LampSegments.marker(7,position);
      check(packets.length==(position<0?1:2),"bounded writes");
      int count=0;
      for(int i=0;i<90;i++){
        int carrier=0;
        for(byte[] packet:packets)if((packet[19+i/8]&(128>>(i&7)))!=0){carrier++;if(packet[17]!=0)count++;}
        check(carrier==1,"each LED written once");
      }
      check(count==(position<0?0:7),"marker width");
    }
    byte[] middle=LampSegments.marker(7,45)[1];
    int hs=((middle[15]&255)<<8)|(middle[16]&255);
    check(hs>>>7==14&&middle[17]==26,"middle marker is warm orange and slightly brighter");
    System.out.println("LampFrequencyTest OK");
  }
}
