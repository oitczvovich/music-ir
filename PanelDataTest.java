package local.music.irtest;
public class PanelDataTest {
 public static void main(String[] args){
  assert PanelData.sleeveDp(false,369,730)==152;
  assert PanelData.sleeveDp(false,369,822)==152;
  assert PanelData.sleeveDp(false,320,730)==128;
  assert PanelData.creditLines("Исполнитель · Альбом").equals("Исполнитель\nАльбом");
  assert PanelData.creditLines("Исполнитель").equals("Исполнитель");
  assert PanelData.sleeveDp(true,820,320)==104;
  assert PanelData.sleeveDp(true,640,255)==70;
  assert PanelData.sleeveDp(false,320,565)==84;
  PanelData x=new PanelData("Default · Вразброс · Очередь: 2\nAIMP · играет\nГадюка\nНоль · Школа жизни");
  assert x.title.equals("Гадюка")&&x.by.equals("Ноль · Школа жизни")&&x.count.equals("2")&&x.playing;
  PanelData y=new PanelData("FiiO Music · не играет\nSong");
  assert y.title.equals("Song")&&!y.playing&&y.count.isEmpty();
  assert new PanelData("Нет сеанса").title.equals("Нет сеанса");
  assert PanelData.theme("deck")==1&&PanelData.theme("vinyl")==0&&PanelData.theme("?")==0;
  System.out.println("Theme preferences and AIMP/FiiO fields OK");
 }
}