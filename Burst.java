package local.music.irtest;
import java.util.Arrays;
final class Burst {
 static int[] make(int[] a,int mode){
  if(a.length!=68 || mode<0 || mode>2)throw new IllegalArgumentException();
  if(mode==0)return a.clone();
  int[] tail=mode==1?new int[]{9000,2250,560,10000}:a;
  int[] result=Arrays.copyOf(a,68+tail.length);
  int gap=108000;
  for(int i=0;i<67;i++)gap-=a[i];
  if(gap<=0)throw new IllegalArgumentException();
  result[67]=gap;
  System.arraycopy(tail,0,result,68,tail.length);
  return result;
 }
}
