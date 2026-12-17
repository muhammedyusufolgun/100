package com.olgun.yuz;

import android.content.Context;
import android.animation.ValueAnimator;
import android.view.animation.DecelerateInterpolator;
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
    private float drawnLevel;
    private ValueAnimator sweep;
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

    // One brief sweep; no looping timer.
    public void setLevel(int next,boolean animate){
        next=Math.max(0,Math.min(100,next));
        if(initialized&&next==level)return;
        boolean first=!initialized;
        initialized=true;
        level=next;
        percentage="%"+level;
        setContentDescription("Şarj yüzde "+level);
        if(animate&&isAttachedToWindow()&&getWindowVisibility()==VISIBLE)
            animateSweep(first?0f:drawnLevel);
        else{stopSweep();invalidate();}
    }
    private void animateSweep(float from){
        if(sweep!=null)sweep.cancel();
        sweep=ValueAnimator.ofFloat(from,(float)level);
        sweep.setDuration(420);
        sweep.setInterpolator(new DecelerateInterpolator());
        sweep.addUpdateListener(a->{drawnLevel=(Float)a.getAnimatedValue();invalidate();});
        sweep.start();
    }
    public void animateAppearance(){
        if(initialized&&getWindowVisibility()==VISIBLE&&isAttachedToWindow())animateSweep(0f);
    }
    private void stopSweep(){
        if(sweep!=null){sweep.cancel();sweep=null;}
        drawnLevel=level;
    }
    @Override protected void onDetachedFromWindow(){stopSweep();super.onDetachedFromWindow();}
    @Override protected void onWindowVisibilityChanged(int visibility){
        super.onWindowVisibilityChanged(visibility);
        if(visibility!=VISIBLE)stopSweep();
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
        if(drawnLevel>=100f)c.drawCircle(cx,cy,radius,ring);
        else if(drawnLevel>0f)c.drawArc(circle,-90f,drawnLevel*3.6f,false,ring);
        c.drawText(percentage,cx,baseline,text);
    }
}
