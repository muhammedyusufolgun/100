package com.olgun.yuz.metin;
public final class RingGeometryTest {
    public static void main(String[] args) {
        int[][] sizes={{320,480},{360,800},{412,915},{1080,2640},{1080,2400},{1440,3088},
            {800,360},{1920,1080},{1080,1080},{600,1280},{2000,800}};
        for(int[] s:sizes){
            RingGeometry g=RingGeometry.create(s[0],s[1]);
            if(g.cx!=s[0]/2f||g.cy!=s[1]/2f||g.radius<=0||
                    g.radius+g.stroke/2f>Math.min(s[0],s[1])/2f||g.stroke<=0)
                throw new AssertionError("Ring does not fit");
        }
        System.out.println("PASS: single centered circular indicator on 11 screen sizes");
    }
}
