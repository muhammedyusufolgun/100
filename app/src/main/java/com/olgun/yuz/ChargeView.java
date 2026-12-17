package com.olgun.yuz;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** One green circle, centered percentage and a completely black background. */
public final class ChargeView extends View {
    private final Paint ring=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF circle=new RectF();
    private float cx,cy,radius,baseline;
    private int level;
    private String percentage="%0";
    private boolean initialized;

    public ChargeView(Context context){
        super(context);
        setBackgroundColor(Color.BLACK);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeCap(Paint.Cap.ROUND);
        text.setTypeface(Typeface.create("sans-serif-black",Typeface.BOLD));
        text.setTextAlign(Paint.Align.CENTER);
        text.setColor(0xff64f78b);
    }

    // No frame timer or continuous animation; only a changed reported % invalidates the view.
    public void setLevel(int next,boolean animate){
        next=Math.max(0,Math.min(100,next));
        if(initialized&&next==level)return;
        initialized=true;
        level=next;
        percentage="%"+level;
        setContentDescription("Şarj yüzde "+level);
        invalidate();
    }
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){
        RingGeometry geo=RingGeometry.create(w,h);
        cx=geo.cx;cy=geo.cy;radius=geo.radius;
        if(radius<=0)return;
        ring.setStrokeWidth(geo.stroke);
        circle.set(cx-radius,cy-radius,cx+radius,cy+radius);
        text.setTextSize(radius*.76f);
        float max=text.measureText("%100");
        if(max>radius*1.60f)text.setTextSize(text.getTextSize()*radius*1.60f/max);
        Paint.FontMetrics fm=text.getFontMetrics();
        baseline=cy-(fm.ascent+fm.descent)/2;
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        if(radius<=0)return;
        // The progress track and the illuminated arc share one circular outline.
        ring.setColor(0xff103b20);
        c.drawCircle(cx,cy,radius,ring);
        ring.setColor(0xff64f78b);
        if(level==100)c.drawCircle(cx,cy,radius,ring);
        else if(level>0)c.drawArc(circle,-90f,level*3.6f,false,ring);
        c.drawText(percentage,cx,baseline,text);
    }
}
