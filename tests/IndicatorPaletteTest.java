package com.olgun.yuz.metin;
import java.util.HashSet;
public final class IndicatorPaletteTest {
    public static void main(String[] args){
        if(IndicatorPalette.COLORS.length!=20||IndicatorPalette.NAMES.length!=20)throw new AssertionError("20 colors required");
        if(IndicatorPalette.COLORS[0]!=0xffe30a17||IndicatorPalette.DEFAULT!=IndicatorPalette.COLORS[0])throw new AssertionError("flag red default");
        HashSet<Integer> set=new HashSet<>();
        for(int color:IndicatorPalette.COLORS){
            if(color==0xff000000||(color>>>24)!=255||!set.add(color)||!IndicatorPalette.valid(color))throw new AssertionError("invalid or duplicate color");
        }
        if(IndicatorPalette.sanitize(0xff000000)!=IndicatorPalette.DEFAULT)throw new AssertionError("invalid color fallback");
        System.out.println("PASS: twenty distinct non-black colors, flag red default");
    }
}
