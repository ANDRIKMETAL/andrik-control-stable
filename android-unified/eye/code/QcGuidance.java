package com.andrikmetal.eyelocal;

final class QcGuidance {
 static final int PAGE=8,CAP=40;
 enum Kind {
  BLACK("Почти чёрный участок","Если это не задуманный уход в чёрное, проверь границы перехода или верни исходный кадр."),
  WHITE("Почти белый участок","Проверь, вспышка ли это по задумке. Если детали есть в исходнике, попробуй снизить яркость или экспозицию."),
  FREEZE("Возможное замирание","Посмотри несколько секунд вокруг отметки. Если кадр завис только после экспорта, замени этот отрезок исходником."),
  JUMP("Резкий перепад яркости","Сравни соседние планы. Если скачок не задуман, выровняй яркость по обе стороны стыка."),
  SILENCE("Почти нет звука","Прослушай участок в наушниках. Если пауза не задумана, проверь громкость, отключение звука и границы дорожки."),
  CLIPPING("Возможная перегрузка звука","Прислушайся к хрипу. Если перегрузка уже в источнике, нужна чистая дорожка: снижение громкости не восстановит срезанные пики.");
  final String label,hint;
  Kind(String label,String hint){this.label=label;this.hint=hint;}
 }
 static int pages(int total){return (Math.min(CAP,Math.max(0,total))+PAGE-1)/PAGE;}
 static long previewFrame(long from,long to,long duration){
  if(duration<1)return -1;
  long a=Math.min(duration-1,Math.max(0,from)),b=Math.min(duration-1,Math.max(a,to));
  return a+(b-a)/2;
 }
}
