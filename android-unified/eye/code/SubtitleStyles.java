package com.andrikmetal.eyelocal;

import android.graphics.Typeface;

final class SubtitleStyles {
 static String[] fonts(){return new String[]{"Стандартный","Жирный","Узкий","С засечками","Моноширинный"};}
 static String[] looks(){return new String[]{"Карточка ANDRIK","Белый на чёрной подложке","Белый с тенью","Акцент с тенью","Чёрный на светлой подложке"};}
 private static final String[] FAMILIES={"sans-serif-medium","sans-serif","sans-serif-condensed","serif","monospace"};
 static Typeface font(int index){return Typeface.create(FAMILIES[index],index==1?Typeface.BOLD:Typeface.NORMAL);}
 static int ink(int look,int accent){return switch(look){case 3->accent;case 4->0xff080c13;default->0xfff2fbff;};}
 static int panel(int look){return switch(look){case 1->0xb8000000;case 2,3->0;case 4->0xefeff8ff;default->0xd91a2d3e;};}
}
