package com.olgun.yuz;

import java.util.ArrayList;
import java.util.List;
import java.util.Collections;

/** Independent, density-agnostic layout: exactly one rectangle per percentage point. */
public final class TileGeometry {
    public static final int COUNT = 100;
    public static final class Cell {
        private final float left,top,right,bottom;
        private final int row;
        Cell(float left,float top,float right,float bottom,int row) {
            this.left=left;this.top=top;this.right=right;this.bottom=bottom;this.row=row;
        }
        public float left(){return left;}
        public float top(){return top;}
        public float right(){return right;}
        public float bottom(){return bottom;}
        public int row(){return row;}
    }
    private static final class Strip {
        final float left, top, right, bottom;
        final int row;
        int count = 1;
        Strip(float l, float t, float r, float b, int row) {
            left=l; top=t; right=r; bottom=b; this.row=row;
        }
        float width() { return right-left; }
    }
    public static final class Layout {
        private final List<Cell> cells;
        private final float cx,cy,radius;
        private final int rows;
        Layout(List<Cell> cells,float cx,float cy,float radius,int rows) {
            this.cells=cells;this.cx=cx;this.cy=cy;this.radius=radius;this.rows=rows;
        }
        public List<Cell> cells(){return cells;}
        public float cx(){return cx;}
        public float cy(){return cy;}
        public float radius(){return radius;}
        public int rows(){return rows;}
    }
    public static Layout create(float w, float h) {
        if (w <= 0 || h <= 0) return new Layout(Collections.emptyList(), w/2, h/2, 0, 0);
        float shortSide=Math.min(w,h), cx=w/2, cy=h/2;
        float pad=shortSide*.022f, radius=shortSide*.375f;
        float exclusion=radius+shortSide*.025f;
        int rows=Math.max(6, Math.min(23, Math.round((float)Math.sqrt(COUNT*h/w)*1.12f)));
        float rh=(h-2*pad)/rows;
        List<Strip> strips=new ArrayList<>();
        // Ordering begins at the bottom, so a rising charge fills upwards.
        for(int i=rows-1;i>=0;i--) {
            float top=pad+i*rh, bottom=pad+(i+1)*rh;
            float dy = cy < top ? top-cy : (cy > bottom ? cy-bottom : 0);
            if (dy >= exclusion) {
                strips.add(new Strip(pad,top,w-pad,bottom,i));
            } else {
                float dx=(float)Math.sqrt(exclusion*exclusion-dy*dy);
                if(cx-dx>pad) strips.add(new Strip(pad,top,cx-dx,bottom,i));
                if(cx+dx<w-pad) strips.add(new Strip(cx+dx,top,w-pad,bottom,i));
            }
        }
        int assigned=strips.size();
        // Repeatedly split the widest remaining strip. All rows keep the same height.
        while(assigned<COUNT) {
            Strip best=strips.get(0);
            for(Strip s:strips) if(s.width()/s.count>best.width()/best.count) best=s;
            best.count++; assigned++;
        }
        List<Cell> cells=new ArrayList<>(COUNT);
        for(Strip s:strips) {
            float cw=s.width()/s.count;
            for(int i=0;i<s.count;i++)
                cells.add(new Cell(s.left+i*cw,s.top,s.left+(i+1)*cw,s.bottom,s.row));
        }
        return new Layout(Collections.unmodifiableList(cells),cx,cy,radius,rows);
    }
}
