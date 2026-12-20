package com.olgun.yuz.metin;

/** The permitted colors are opaque and distinct from the black background. */
final class IndicatorPalette {
    static final int DEFAULT=0xffe30a17;
    static final int[] COLORS={
        DEFAULT,0xffff6d00,0xffffad33,0xffffeb3b,0xffaeea00,
        0xff4de378,0xff69f0ae,0xff00bfa5,0xff18ffff,0xff40c4ff,
        0xff448aff,0xff536dfe,0xffb45cff,0xffce93d8,0xfff500a0,
        0xffff80ab,0xffff8a80,0xffc49a6c,0xffc0c0c0,0xffffffff
    };
    static final String[] NAMES={
        "Bayrak kırmızısı","Turuncu","Kehribar","Sarı","Limon yeşili",
        "Yeşil","Nane yeşili","Turkuaz","Camgöbeği","Açık mavi",
        "Mavi","Çivit mavisi","Mor","Lavanta","Fuşya",
        "Pembe","Mercan","Açık kahverengi","Gümüş","Beyaz"
    };
    static boolean valid(int color){
        for(int value:COLORS)if(value==color)return true;
        return false;
    }
    static int sanitize(int color){return valid(color)?color:DEFAULT;}
    private IndicatorPalette(){}
}
