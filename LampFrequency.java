package local.music.irtest;

import java.util.Arrays;

/** A short-window log-frequency center, not a polyphonic pitch detector. */
final class LampFrequency {
  static final int SIZE=2048, FRAMES=1920;
  private static final double LOG_LOW=Math.log(60), LOG_SPAN=Math.log(8000)-LOG_LOW;
  private static final double[] WINDOW=new double[FRAMES], COS=new double[SIZE/2], SIN=new double[SIZE/2];
  static {
    for(int i=0;i<FRAMES;i++)WINDOW[i]=0.5-0.5*Math.cos(2*Math.PI*i/(FRAMES-1));
    for(int i=0;i<SIZE/2;i++){COS[i]=Math.cos(-2*Math.PI*i/SIZE);SIN[i]=Math.sin(-2*Math.PI*i/SIZE);}
  }
  private final double[] re=new double[SIZE],im=new double[SIZE];
  int position(short[] pcm){
    if(pcm.length!=FRAMES*2)throw new IllegalArgumentException("Expected 40 ms stereo PCM");
    double left=0,right=0;
    for(int i=0;i<FRAMES;i++){double l=pcm[2*i],r=pcm[2*i+1];left+=l*l;right+=r*r;}
    if(Math.max(left,right)<FRAMES*72.0*72.0)return -1;
    int channel=left>=right?0:1;
    Arrays.fill(im,0);
    for(int i=0;i<SIZE;i++){
      int reverse=Integer.reverse(i)>>>21;
      re[reverse]=i<FRAMES?pcm[2*i+channel]*WINDOW[i]:0;
    }
    for(int width=2;width<=SIZE;width<<=1){
      int span=width/2, step=SIZE/width;
      for(int base=0;base<SIZE;base+=width)for(int j=0;j<span;j++){
        int a=base+j,b=a+span,k=j*step;
        double rr=re[b]*COS[k]-im[b]*SIN[k], ii=re[b]*SIN[k]+im[b]*COS[k];
        re[b]=re[a]-rr;im[b]=im[a]-ii;re[a]+=rr;im[a]+=ii;
      }
    }
    double weighted=0,total=0;
    for(int i=3;i<=341;i++){
      double power=re[i]*re[i]+im[i]*im[i];
      weighted+=power*Math.log(i*48000.0/SIZE);total+=power;
    }
    if(total<1)return -1;
    return Math.max(0,Math.min(89,(int)Math.round(89*(weighted/total-LOG_LOW)/LOG_SPAN)));
  }
}
