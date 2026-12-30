package local.music.irtest;
import java.util.*;
public class TargetsTest {
 public static void main(String[] args){
  Set<String> names=new HashSet<>();
  for(int i=0;i<Targets.labels.length;i++){
   String n=Targets.file(i,123L);assert n.matches("(Denon|TEAC)-[a-zA-Z0-9-]+-123.csv") && names.add(n);
  }
  assert names.contains("TEAC-CD-Pause-123.csv") && names.contains("Denon-Bluetooth-123.csv") && names.contains("TEAC-CD-Next-123.csv");
  for(String source:new String[]{"USB","Tape","CD"}){
   for(String op:(source.equals("Tape")?new String[]{"Play","Stop","Pause","FF","REW"}:new String[]{"Play","Stop","Pause","Prev","Next"})){
    String id="TEAC-"+source+"-"+op;
    assert names.contains(id+"-123.csv"):id;
    assert Targets.labels[Arrays.asList(Targets.ids).indexOf(id)].contains(source.equals("Tape")?"Кассета":source);
   }
  }
  for(String source:new String[]{"CD","USB"}) for(String op:new String[]{"FF","REW"})assert !names.contains("TEAC-"+source+"-"+op+"-123.csv");
  System.out.println(names.size()+" unique targets");
 }
}
