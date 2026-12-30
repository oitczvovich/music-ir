package local.music.irtest;
import java.nio.ByteBuffer;
class Rows {
 static int rate(int n,long start,long end){return n<2||end<=start?0:(int)Math.round((n-1)*1e9/(end-start));}
 static boolean bands(int[] v){
  int[] sm=new int[v.length/6];
  for(int j=0;j<sm.length;j++){
   int sum=0;for(int k=0;k<6;k++)sum+=v[j*6+k];sm[j]=(sum+3)/6;
  }
  int n=edges(sm);return n>=3 && n<=24;
 }
 static boolean captureOK(Long ns,Integer actual,int max){
  return ns!=null && actual!=null && Math.abs(ns-250000L)<=15000L && actual>=max*0.95;
 }
 static int iso(int speed,int max){return Math.min(max,speed<=60?800:speed<=250?1600:max);}
 static int boost(int x){return (int)Math.round(Math.sqrt(255.0*x));}
 static class Flash {
  int previous=-1; long until;
  boolean update(int level,long time){
   if(previous>=0 && level-previous>=Math.max(6,previous/4))until=time+600;
   previous=level;return time<until;
  }
 }
 static int[] read(ByteBuffer b,int w,int h,int stride,int pixel){
  int[] out=new int[h]; int start=b.position();
  int x0=0, best=-1;
  for(int s=0;s<16;s++){
   int top=0;
   for(int y=0;y<h;y+=4){int level=0;for(int j=0;j<8;j++)level+=b.get(start+y*stride+pixel*((s*8+j)*w/128))&255;top=Math.max(top,level);}
   if(top>best){best=top;x0=s;}
  }
  for(int y=0;y<h;y++){
   int sum=0;
   for(int j=0;j<32;j++)sum+=b.get(start+y*stride+pixel*((x0*32+j)*w/512))&255;
   out[y]=(sum+16)/32;
  }
  return out;
 }
 static int quality(int[] v){
  int lo=255,hi=0;for(int a:v){lo=Math.min(lo,a);hi=Math.max(hi,a);}
  int n=edges(v);return n<3||n>55?0:Math.min(n,20)*Math.min(hi-lo,90);
 }
 static int edges(int[] v){
  int min=255,max=0;for(int a:v){min=Math.min(min,a);max=Math.max(max,a);}
  if(max-min<6)return 0;
  int low=min+(max-min)/3,high=max-(max-min)/3,n=0;
  boolean on=v[0]>(max+min)/2;
  for(int a:v)if(on?a<low:a>high){n++;on=!on;}
  return n;
 }
}
