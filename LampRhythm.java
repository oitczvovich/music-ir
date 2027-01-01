package local.music.irtest;

/** 48 kHz stereo PCM, analyzed one 40 ms block at a time. No samples retained. */
public final class LampRhythm {
  public enum Mode {
    FREQUENCY("Частотный маркер"), BAR("Столбик громкости"), FLOW("Цветной перелив"), BEAT("Пульс в такт"), BASS("Басы"), MID("Голосовой диапазон"), TONE("Тёплый / холодный"), LEVEL("Громкость записи");
    final String label;
    Mode(String s){label=s;}
    boolean spatial(){return this==BAR||this==FREQUENCY;}
    static Mode fromPreference(String name){
      if(name==null)return FLOW;
      try{return valueOf(name);}catch(IllegalArgumentException unknown){return FLOW;}
    }
  }
  public static final class Frame {
    final double level,bass,mid,high,pulse,phase;
    Frame(double l,double b,double m,double h,double p,double f){level=l;bass=b;mid=m;high=h;pulse=p;phase=f;}
  }
  private final double[] low=new double[2], lower=new double[2], upper=new double[2];
  private double average,pulse,phase;
  private int refractory;
  public Frame measure(short[] pcm,int count){
    double all=0,b=0,m=0,h=0;
    for(int i=0;i<count;i++){
      int ch=i&1;double x=pcm[i]/32768.0;
      low[ch]+=.018*(x-low[ch]);lower[ch]+=.046*(x-lower[ch]);upper[ch]+=.33*(x-upper[ch]);
      double middle=upper[ch]-lower[ch], treble=x-upper[ch];
      all+=x*x;b+=low[ch]*low[ch];m+=middle*middle;h+=treble*treble;
    }
    if(count==0||all==0){pulse=0;average*=.78;refractory=0;return new Frame(0,0,0,0,0,phase);}
    double level=Math.sqrt(all/count),bass=Math.sqrt(b/count), mid=Math.sqrt(m/count),high=Math.sqrt(h/count);
    double attack=bass+.28*level;
    if(refractory>0)refractory--;
    if(refractory==0&&attack>.018&&attack>average*1.35+.008){pulse=Math.min(1,.48+attack*2);refractory=9;}
    else pulse*=.69;
    average+=.13*(attack-average);
    if(level>.0015)phase=(phase+0.026+0.045*pulse)%6;
    return new Frame(level,bass,mid,high,pulse,phase);
  }
  public static int[] color(Mode mode,Frame f){
    if(f.level<.0015)return new int[]{0,0,0};
    switch(mode){
      case FLOW:
        int sector=(int)f.phase;
        int fade=(int)Math.round(255*(f.phase-sector));
        double glow=Math.min(.74,.26+.18*f.pulse+.55*f.level);
        switch(sector){
          case 0:return scale(255,fade,0,glow);
          case 1:return scale(255-fade,255,0,glow);
          case 2:return scale(0,255,fade,glow);
          case 3:return scale(0,255-fade,255,glow);
          case 4:return scale(fade,0,255,glow);
          default:return scale(255,0,255-fade,glow);
        }
      case BEAT:return scale(255,155,37,.055+.83*f.pulse);
      case BASS:return scale(255,53,18,.035+3.1*f.bass);
      case MID:return scale(135,64,255,.035+3.1*f.mid);
      case TONE:
        double t=f.high/(f.bass+f.high+.000001);
        return scale((int)(255-205*t),(int)(125+25*t),(int)(30+225*t),.15+1.6*f.level);
      default:return scale(20,255,190,.035+2.25*f.level);
    }
  }
  private static int[] scale(int r,int g,int b,double gain){
    double k=Math.min(.94,Math.max(0,gain));
    return new int[]{(int)Math.round(r*k),(int)Math.round(g*k),(int)Math.round(b*k)};
  }
}
