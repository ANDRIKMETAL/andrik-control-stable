package com.andrikmetal.eyelocal;
import java.util.List;

public final class CreativeStoryboardTest {
 public static void main(String[] args){
  var sources=List.of(new CreativeStoryboard.Source(6000,100,false,"",""),
   new CreativeStoryboard.Source(7500,100,false,"",""),new CreativeStoryboard.Source(8100,100,false,"",""));
  var first=CreativeStoryboard.build(sources,"Поздний дождь\nЛира открывает окно\nБелый свет",10000,1,1,0,CreativeStoryboard.Mode.TRAILER,null,0);
  check(first.length()==10000&&first.pieces().size()<=12&&first.pieces().get(0).source()==0);
  var alt=CreativeStoryboard.build(sources,"Лес",11000,2,0,1,CreativeStoryboard.Mode.SONG,null,0);
  check(alt.pieces().get(0).source()==1&&CreativeStoryboard.prompts(alt).contains("Kling / Flow"));
  var locked=List.of(sources.get(0),new CreativeStoryboard.Source(7500,100,true,"Закреплена","Камера"),sources.get(2));
  var preserved=CreativeStoryboard.build(locked,"Сценарий",10000,2,2,2,CreativeStoryboard.Mode.SCRIPT,null,0);
  var pinned=preserved.pieces().stream().filter(p->p.source()==1).findFirst().orElseThrow();
  check(pinned.offset()==0&&pinned.length()==7500&&pinned.name().equals("Закреплена")&&pinned.note().equals("Камера"));
  reject(()->CreativeStoryboard.build(locked,"x",5000,2,1,0,CreativeStoryboard.Mode.SCRIPT,null,0));
  reject(()->CreativeStoryboard.build(sources,"",5000,2,1,0,CreativeStoryboard.Mode.SCRIPT,null,0));
  var viz=CreativeStoryboard.build(sources,"",40000,2,1,0,CreativeStoryboard.Mode.VISUALIZER,null,0);
  check(viz.length()==21600);
  var song=CreativeStoryboard.build(sources,"[Куплет] Лес\n[Припев] Огонь\n[Соло] Силуэт гитариста",9000,2,1,0,CreativeStoryboard.Mode.SONG,null,0);
  check(song.pieces().get(0).name().equals("Куплет")&&song.pieces().get(1).name().equals("Припев")
    &&!song.pieces().get(0).note().contains("[Куплет]"));
  for(int millis=350;millis<32000;millis+=43){
   for(int variant=0;variant<3;variant++){
    var p=CreativeStoryboard.build(sources,"Тест",millis,3,variant,variant,CreativeStoryboard.Mode.LYRICS,null,0);
    check(p.length()<=millis&&p.length()>0&&p.pieces().size()<=12);
    check(p.pieces().stream().allMatch(s->s.length()>=350&&s.offset()+s.length()<=sources.get(s.source()).length()));
   }
  }
  System.out.println("CREATIVE STORYBOARD PASS");
 }
 private static void reject(Runnable r){try{r.run();throw new AssertionError();}catch(IllegalArgumentException expected){}}
 private static void check(boolean yes){if(!yes)throw new AssertionError();}
}
