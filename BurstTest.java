package local.music.irtest;
import java.util.*;
import java.nio.file.*;
public class BurstTest {
 public static void main(String[] args)throws Exception{
 String line=Files.readAllLines(Paths.get("assets/signals")).stream().filter(x->x.startsWith("trial803601fe:")).findFirst().get();
 int[] a=Arrays.stream(line.split(":")[1].split(" ")).mapToInt(Integer::parseInt).toArray(),copy=a.clone();
 for(int mode=0;mode<3;mode++){
 int[] p=Burst.make(a,mode);
 assert Arrays.equals(copy,a);assert Arrays.equals(Arrays.copyOf(p,67),Arrays.copyOf(a,67));
 assert Arrays.stream(p).min().getAsInt()>0 && Arrays.stream(p).sum()<200000;
 if(mode==0)assert Arrays.equals(p,a);
 else {assert Arrays.stream(p,0,68).sum()==108000;
 assert Arrays.equals(Arrays.copyOfRange(p,68,p.length),mode==1?new int[]{9000,2250,560,10000}:a);}
 }System.out.println("3 burst modes OK");
 }
}
