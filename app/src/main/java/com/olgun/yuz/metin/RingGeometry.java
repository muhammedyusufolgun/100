package com.olgun.yuz.metin;
/** Geometry of a single circle. Pure Java so the layout is testable without Android. */
public final class RingGeometry {
    public final float cx,cy,radius,stroke;
    private RingGeometry(float x,float y,float r,float s){cx=x;cy=y;radius=r;stroke=s;}
    public static RingGeometry create(float width,float height){
        if(width<=0||height<=0)return new RingGeometry(0,0,0,0);
        float r=Math.min(width,height)*.40f;
        return new RingGeometry(width/2f,height/2f,r,Math.max(1f,r*.025f));
    }
}
