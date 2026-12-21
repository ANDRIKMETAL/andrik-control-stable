package com.andrikmetal.eyelocal;

import java.util.List;
import java.util.Map;

public final class PartMarkerBankTest {
 private static void check(boolean value){if(!value)throw new AssertionError();}
 public static void main(String[] args){
  var marks=List.of(new PartMarkerBank.Mark(0,1000,71),new PartMarkerBank.Mark(2,2500,63),
   new PartMarkerBank.Mark(1,4300,88),new PartMarkerBank.Mark(2,5000,68));
  var edits=List.of(new AudioCutTrack.Span(2000,3100),new AudioCutTrack.Span(800,1500),
   new AudioCutTrack.Span(4000,4550));
  var mapped=PartMarkerBank.place(marks,edits,500,2600);
  check(mapped.equals(List.of(new PartMarkerBank.Placed(1000,2,1),new PartMarkerBank.Placed(1800,0,0))));
  var viewed=PartMarkerBank.visibleSource(edits,500,2600);
  check(viewed.equals(List.of(new PartMarkerBank.Range(800,1500),new PartMarkerBank.Range(2000,3100),new PartMarkerBank.Range(4000,4300))));
  String source="content://fixture/аудио;#1";
  var bank=PartMarkerBank.replace(Map.of(),source,marks,List.of(source));
  check(PartMarkerBank.decode(PartMarkerBank.encode(bank)).equals(bank));
  check(PartMarkerBank.decode("1\n###|9,0,0").isEmpty());
  check(PartMarkerBank.keep(bank,List.of("content://fixture/else")).isEmpty());
  check(PartMarkerBank.place(marks,List.of(new AudioCutTrack.Span(0,1600)),1600,1600).isEmpty());
  System.out.println("PART MARKER BANK PASS");
 }
}
