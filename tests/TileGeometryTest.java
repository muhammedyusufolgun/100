package com.olgun.yuz;
public final class TileGeometryTest {
    public static void main(String[] args) {
        int[][] sizes={{360,800},{412,915},{1080,2640},{800,360},{915,412},
            {1920,1080},{1440,1440},{320,480},{768,1024},{1080,1920},{1000,200}};
        for(int[] size:sizes) {
            var layout=TileGeometry.create(size[0],size[1]);
            if(layout.cells().size()!=100) throw new AssertionError("count");
            float h=layout.cells().get(0).bottom()-layout.cells().get(0).top();
            for(var c:layout.cells()) {
                if(c.left()<0 || c.top()<0 || c.right()>size[0]+.01f ||
                    c.bottom()>size[1]+.01f || c.right()<=c.left() ||
                    Math.abs(c.bottom()-c.top()-h)>.01f) throw new AssertionError("rectangle");
                float x=Math.max(c.left(),Math.min(layout.cx(),c.right()));
                float y=Math.max(c.top(),Math.min(layout.cy(),c.bottom()));
                if(Math.hypot(x-layout.cx(),y-layout.cy())+0.01<layout.radius())
                    throw new AssertionError("circle overlap");
            }
            for(int i=0;i<100;i++) for(int j=i+1;j<100;j++){
                var a=layout.cells().get(i);var b=layout.cells().get(j);
                if(Math.min(a.right(),b.right())-Math.max(a.left(),b.left())>.01f &&
                    Math.min(a.bottom(),b.bottom())-Math.max(a.top(),b.top())>.01f)
                    throw new AssertionError("tile overlap");
            }
        }
        System.out.println("PASS: 100 tiles, equal row heights, non-overlap, 11 viewport sizes");
    }
}
