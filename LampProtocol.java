package local.music.irtest;

/** Packet builders for Happy Lighting-style BLE lamps and beat→color mapping. Pure logic, unit-tested. */
public final class LampProtocol {
  // Interoperability framing documented by ArthurPierce23/surplife-ble (MIT).
  public static final String ZENGGE_SERVICE="0000ffff-0000-1000-8000-00805f9b34fb";
  public static final String ZENGGE_WRITE="0000ff01-0000-1000-8000-00805f9b34fb";
  public static final String ZENGGE_NOTIFY="0000ff02-0000-1000-8000-00805f9b34fb";
  private static byte[] zenggeFrame(int seq,byte... inner){
    byte[] out=new byte[8+inner.length];
    out[1]=(byte)seq;out[2]=(byte)0x80;out[5]=(byte)inner.length;
    out[6]=(byte)(inner.length+1);out[7]=0x0b;
    System.arraycopy(inner,0,out,8,inner.length);return out;
  }
  public static byte[] zenggePower(int seq,boolean on){
    return zenggeFrame(seq,(byte)0x71,(byte)(on?0x23:0x24),(byte)0x0f,(byte)(on?0xa3:0xa4));
  }
  public static byte[] zenggeColor(int seq,int r,int g,int b){
    r=cl(r)&255;g=cl(g)&255;b=cl(b)&255;
    int hi=Math.max(r,Math.max(g,b)),lo=Math.min(r,Math.min(g,b)),d=hi-lo;
    double h=d==0?0:hi==r?(g-b)/(double)d:hi==g?2+(b-r)/(double)d:4+(r-g)/(double)d;
    int hue=Math.floorMod((int)Math.round(h*30),180);
    byte[] inner=new byte[13];inner[0]=0x3b;inner[1]=(byte)0xa1;inner[2]=(byte)hue;
    // At the controller's 1% brightness floor, zero saturation would produce white.
    inner[3]=(byte)(hi==0?100:Math.round(100f*d/hi));inner[4]=(byte)Math.max(1,Math.round(100f*hi/255));
    return zenggeFrame(seq,inner);
  }
  public static final String SERVICE = "0000fa00-0000-1000-8000-00805f9b34fb";
  public static final String WRITE = "0000fa02-0000-1000-8000-00805f9b34fb";
  public static final String NOTIFY = "0000fa01-0000-1000-8000-00805f9b34fb";

  private LampProtocol() {}

  /** Triones/HappyLighting color frame: 45 0c 01 r g b then zero padding to 14 bytes. */
  public static byte[] color(int r,int g,int b){
    byte[] p=new byte[14];
    p[0]=(byte)0x45;p[1]=0x0c;p[2]=0x01;p[3]=cl(r);p[4]=cl(g);p[5]=cl(b);p[12]=0x33;p[13]=0x02;
    return p;
  }
  public static byte[] power(boolean on){byte[] p=new byte[4];p[0]=(byte)0x44;p[1]=0x61;p[2]=(byte)(on?1:0);return p;}

  static byte cl(int v){return (byte)Math.max(0,Math.min(255,v));}

  /** Map a bass-energy 0..1 (linear) to a color. Quiet = deep blue, loud = warm white/red. */
  public static int[] beatColor(double level,int[] base){
    double x=Math.max(0,Math.min(1,level));
    if(base==null){ // hue sweep by energy: blue→violet→red→warm white
      int r=(int)(255*Math.max(0,Math.min(1,x*1.8)));
      int g=(int)(255*Math.max(0,x*0.6-0.35));
      int b=(int)(255*Math.max(0,1-x*1.4));
      return new int[]{r,g,b};
    }
    double f=0.35+0.65*x;
    return new int[]{(int)(base[0]*f),(int)(base[1]*f),(int)(base[2]*f)};
  }

  /** Bass share of a magnitude spectrum (bins already positive doubles). Returns 0..1. */
  public static double bass(double[] mag,int sampleRate){
    if(mag==null||mag.length<2)return 0;
    double sum=0,bass=0;
    for(int i=0;i<mag.length;i++){
      double f=(double)i*sampleRate/2/mag.length;
      sum+=mag[i];
      if(f<160)bass+=mag[i];
    }
    if(sum<=0)return 0;
    double share=bass/sum; // 0..~0.5 typically
    return Math.max(0,Math.min(1,share*2.2));
  }
}
