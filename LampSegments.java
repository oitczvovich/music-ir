package local.music.irtest;

import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Experimental, for product 0x0077 only. No configuration writes. */
final class LampSegments {
  static final int WARM_ORANGE=14;
  static final int SPATIAL_LEDS=90;
  static final int SPATIAL_MTU=54; // 51-byte rainbow frame + 3 ATT bytes
  static final int MAX_LEDS=336; // MTU 64: 61 ATT bytes, less 8+11 headers
  private static final Pattern PAYLOAD=Pattern.compile("\"payload\"\\s*:\\s*\"([0-9a-fA-F ]{36,160})\"");
  static final class Reply {
    byte[] pending;
    int seq, index, used;
    byte[] accept(byte[] b){
      if(b.length==0||(b[0]&0x40)==0||(b[0]&3)!=0)return b;
      if(b.length<5){pending=null;return null;}
      int fragment=((b[2]&255)<<8)|(b[3]&255);
      if(fragment==0){
        pending=null;
        if(b.length<8)return null;
        int total=((b[4]&255)<<8)|(b[5]&255);
        if(total>512||total<=b.length-8||(b[6]&255)!=b.length-7)return null;
        pending=new byte[total];seq=b[1]&255;index=1;used=b.length-8;
        System.arraycopy(b,8,pending,0,used);return null;
      }
      boolean end=(fragment&0x8000)!=0;
      int n=b.length-5;
      if(pending==null||seq!=(b[1]&255)||index!=(fragment&0x7fff)||n!=(b[4]&255)
          ||used+n>pending.length||end!=(used+n==pending.length)){pending=null;return null;}
      System.arraycopy(b,5,pending,used,n);used+=n;index++;
      if(!end)return null;
      byte[] complete=pending;pending=null;return complete;
    }
  }
  static byte[] query(int sequence, boolean v7){
    return wrap(sequence,v7?new byte[]{(byte)234,(byte)129,(byte)138,(byte)139}:new byte[]{(byte)129,(byte)138,(byte)139,(byte)150});
  }
  static byte[] paint(int sequence,int count,int from,int end,int hue){
    return paint(sequence,count,from,end,hue,16);
  }
  private static byte[] paint(int sequence,int count,int from,int end,int hue,int value){
    if(count<3||count>MAX_LEDS||from<0||end>count||end<=from||hue<0||hue>=360)throw new IllegalArgumentException("Paint geometry");
    int hs=(hue<<7)|100;
    byte[] p=new byte[11+(count+7)/8];
    p[0]=(byte)0xe1;p[1]=0x0d;p[3]=1;p[4]=80;p[5]=100;
    p[7]=(byte)(hs>>8);p[8]=(byte)hs;p[9]=(byte)value;p[10]=100;
    for(int i=from;i<end;i++)p[11+i/8]|=(byte)(128>>(i%8));
    return wrap(sequence,p);
  }
  static int height(double rms){
    if(rms<=.006)return 0;
    return Math.min(90,(int)Math.round(90*Math.sqrt((rms-.006)/.40)));
  }
  static byte[][] bar(int sequence,int count,int height){
    if(height<0||height>count)throw new IllegalArgumentException("Bar height");
    java.util.List<byte[]> packets=new java.util.ArrayList<>(4);
    if(height<count)packets.add(paint(sequence++,count,height,count,0,0));
    int[] hues={120,WARM_ORANGE,0};
    for(int band=0;band<3;band++){
      int low=count*band/3,end=Math.min(height,count*(band+1)/3);
      if(end>low)packets.add(paint(sequence++,count,low,end,hues[band],band==1?19:16));
    }
    return packets.toArray(new byte[0][]);
  }
  static byte[][] marker(int sequence,int position){
    final int count=90;
    if(position<0)return bar(sequence,count,0);
    if(position>=count)throw new IllegalArgumentException("Marker position");
    int from=Math.max(0,Math.min(83,position-3)),end=from+7;
    byte[] background=paint(sequence,count,0,count,0,0);
    for(int i=from;i<end;i++)background[19+i/8]&=(byte)~(128>>(i&7));
    int hue=position<30?120:position<60?WARM_ORANGE:0;
    return new byte[][]{background,paint(sequence+1,count,from,end,hue,position>=30&&position<60?26:22)};
  }
  private static byte[] wrap(int seq,byte[] p){
    byte[] f=new byte[8+p.length];f[1]=(byte)seq;f[2]=(byte)128;
    f[5]=(byte)p.length;f[6]=(byte)(p.length+1);f[7]=10;
    System.arraycopy(p,0,f,8,p.length);return f;
  }
  // E1 01 segment scene diagnostic, lednetwf_ble issue #83 / Holiday.
  static byte[] testRainbow(int seq,int speed){
    if(speed<1||speed>100)throw new IllegalArgumentException("Scene speed");
    byte a=(byte)0xA1;
    byte[] p={(byte)0xE1,1,0,20,2,2,1,100,(byte)speed,0,a,0,0,0,7,
      a,0,100,100,a,15,100,100,a,30,100,100,a,60,100,100,
      a,90,100,100,a,120,100,100,a,(byte)136,(byte)228,100};
    byte[] packet=wrap(seq,p);packet[7]=11;return packet;
  }
  static byte[] diagnosticScene(int seq,int speed,int scene){
    if(scene==0)return testRainbow(seq,speed);
    if((scene!=1&&scene!=2)||speed<1||speed>100)throw new IllegalArgumentException("Diagnostic scene");
    byte a=(byte)0xA1;
    // Green Grass and Glacier Express: same scene format, different motion and palette.
    byte[] p={(byte)0xE1,1,0,20,(byte)(scene==1?9:6),0,1,100,(byte)speed,0,a,0,0,0,2,
      a,(byte)(scene==1?0x3c:0x5c),(byte)0xe4,100,a,(byte)(scene==1?0x2d:0x4c),(byte)(scene==1?100:0xe4),100};
    byte[] packet=wrap(seq,p);packet[7]=11;return packet;
  }
  static boolean supportsSpatial(int mtu,byte[] data){
    return mtu>=SPATIAL_MTU&&ledCount(data)==SPATIAL_LEDS;
  }
  static int ledCount(byte[] data){
    if(data==null)return 0;
    int start=0;
    if(data.length>=2&&((data[0]&255)!=234||(data[1]&255)!=129)){
      if(data.length>=10&&(data[8]&255)==234&&(data[9]&255)==129)start=8;
      else{
        Matcher m=PAYLOAD.matcher(new String(data,StandardCharsets.US_ASCII));
        if(!m.find())return 0;
        String hex=m.group(1).replace(" ","");
        if((hex.length()&1)!=0)return 0;
        data=new byte[hex.length()/2];
        for(int i=0;i<data.length;i++)data[i]=(byte)Integer.parseInt(hex.substring(i*2,i*2+2),16);
      }
    }
    // EA 81, product 0x0077, single-segment layout. Incomplete state is not evidence.
    if(data.length-start<24||(data[start]&255)!=234||(data[start+1]&255)!=129
        ||data[start+3]!=0||data[start+4]!=119||data[start+23]!=1)return 0;
    int count=(data[start+17]&255)*256+(data[start+18]&255);
    return count>=3&&count<=MAX_LEDS?count:0;
  }
}
