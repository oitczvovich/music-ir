package local.music.irtest;
public class PanelDataTest {
 public static void main(String[] args){
  PanelData x=new PanelData("Default · Вразброс · Очередь: 2\nAIMP · играет\nГадюка\nНоль · Школа жизни");
  assert x.title.equals("Гадюка")&&x.by.equals("Ноль · Школа жизни")&&x.count.equals("2")&&x.playing;
  PanelData y=new PanelData("FiiO Music · не играет\nSong");
  assert y.title.equals("Song")&&!y.playing&&y.count.isEmpty();
  assert new PanelData("Нет сеанса").title.equals("Нет сеанса");
  assert PanelData.theme("deck")==1&&PanelData.theme("vinyl")==0&&PanelData.theme("?")==0;
  System.out.println("Theme preferences and AIMP/FiiO fields OK");
 }
}