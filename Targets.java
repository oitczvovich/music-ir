package local.music.irtest;
final class Targets {
 static final String[] labels={"TEAC · CD Пауза","TEAC · CD Следующий","TEAC · CD Предыдущий","TEAC · CD Старт","TEAC · CD Стоп","TEAC · CD Лоток","TEAC · Кассета Старт","TEAC · Кассета Стоп","TEAC · Кассета Пауза","TEAC · Кассета Вперёд","TEAC · Кассета Назад","Denon · CD","Denon · Phono","Denon · AUX","Denon · Bluetooth","Denon · Громче","Denon · Тише","Denon · Mute","TEAC · USB Старт","TEAC · USB Стоп","TEAC · USB Пауза","TEAC · USB Следующий","TEAC · USB Предыдущий"};
 static final String[] ids={"TEAC-CD-Pause","TEAC-CD-Next","TEAC-CD-Prev","TEAC-CD-Play","TEAC-CD-Stop","TEAC-CD-Tray","TEAC-Tape-Play","TEAC-Tape-Stop","TEAC-Tape-Pause","TEAC-Tape-FF","TEAC-Tape-REW","Denon-CD","Denon-Phono","Denon-AUX","Denon-Bluetooth","Denon-VolUp","Denon-VolDown","Denon-Mute","TEAC-USB-Play","TEAC-USB-Stop","TEAC-USB-Pause","TEAC-USB-Next","TEAC-USB-Prev"};
 static String file(int i,long timestamp){return ids[i]+"-"+timestamp+".csv";}
}