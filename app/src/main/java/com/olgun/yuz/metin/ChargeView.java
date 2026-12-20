package com.olgun.yuz.metin;

import android.content.Context;
import android.animation.ValueAnimator;
import android.view.animation.DecelerateInterpolator;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;
import android.view.MotionEvent;
import android.view.ViewConfiguration;

/** One flag-red circle, centered percentage and a completely black background. */
public final class ChargeView extends View {
    private int indicatorColor=IndicatorPalette.DEFAULT;
    public void setIndicatorColor(int color){
        int chosen=IndicatorPalette.sanitize(color);
        if(indicatorColor!=chosen){indicatorColor=chosen;invalidate();}
    }
    private final Paint ring=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF circle=new RectF();
    private float cx,cy,radius,baseline;
    private int level;
    private float drawnLevel;
    private ValueAnimator sweep;
    private String percentage="%0";
    private boolean initialized;
    private boolean settingsMode, held;
    private Runnable openSettings;
    private final Paint signature=new Paint(Paint.ANTI_ALIAS_FLAG);
    private float downX, downY;
    private final Runnable hold=()->{
        if(!held)return;
        held=false; // One action per press; a new DOWN is required.
        if(!settingsMode&&openSettings!=null){setSettingsMode(true);openSettings.run();}
    };
    public void enableSettingsGesture(Runnable action){openSettings=action;}
    public void setSettingsMode(boolean enabled){
        settingsMode=enabled;
        updateDescription();
        cancelHold();
        invalidate();
    }
    private void cancelHold(){held=false;removeCallbacks(hold);}
    @Override public boolean onTouchEvent(MotionEvent event){
        if(openSettings==null)return super.onTouchEvent(event);
        if(settingsMode)return true;
        switch(event.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                cancelHold();
                downX=event.getX();downY=event.getY();
                if(radius>0&&Math.hypot(downX-cx,downY-cy)<=radius+ring.getStrokeWidth()/2f){
                    held=true;postDelayed(hold,5000L);
                    return true;
                }
                return false;
            case MotionEvent.ACTION_MOVE:
                if(Math.hypot(event.getX()-downX,event.getY()-downY)>ViewConfiguration.get(getContext()).getScaledTouchSlop())cancelHold();
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP:
                cancelHold();return true;
            default:return true;
        }
    }

    public ChargeView(Context context){
        super(context);
        setBackgroundColor(Color.BLACK);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeCap(Paint.Cap.ROUND);
        text.setTypeface(Typeface.create("sans-serif-black",Typeface.BOLD));
        text.setTextAlign(Paint.Align.CENTER);
        text.setColor(indicatorColor);
        signature.setColor(0xffbdbdbd);
        signature.setTextAlign(Paint.Align.CENTER);
        signature.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
    }

    // One brief sweep; no looping timer.
    public void setLevel(int next,boolean animate){
        next=Math.max(0,Math.min(100,next));
        if(initialized&&next==level)return;
        boolean first=!initialized;
        initialized=true;
        level=next;
        percentage="%"+level;
        updateDescription();
        if(animate&&isAttachedToWindow()&&getWindowVisibility()==VISIBLE)
            animateSweep(first?0f:drawnLevel);
        else{stopSweep();invalidate();}
    }
    private void updateDescription(){setContentDescription("Şarj yüzde "+level+(settingsMode?", Muhammed Yusuf OLGUN":""));}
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
    @Override protected void onDetachedFromWindow(){cancelHold();stopSweep();super.onDetachedFromWindow();}
    @Override protected void onWindowVisibilityChanged(int visibility){
        super.onWindowVisibilityChanged(visibility);
        if(visibility!=VISIBLE){cancelHold();stopSweep();}
    }
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){
        RingGeometry geo=RingGeometry.create(w,settingsMode?h*.72f:h);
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
        ring.setColor(Color.rgb((int)(Color.red(indicatorColor)*.28f),(int)(Color.green(indicatorColor)*.28f),(int)(Color.blue(indicatorColor)*.28f)));
        c.drawCircle(cx,cy,radius,ring);
        ring.setColor(indicatorColor);
        if(drawnLevel>=100f)c.drawCircle(cx,cy,radius,ring);
        else if(drawnLevel>0f)c.drawArc(circle,-90f,drawnLevel*3.6f,false,ring);
        text.setColor(indicatorColor);
        c.drawText(percentage,cx,baseline,text);
        if(settingsMode){
            float bottom=cy+radius+ring.getStrokeWidth()/2;
            float size=Math.min(14f*getResources().getDisplayMetrics().scaledDensity,(getHeight()-bottom)*.30f);
            if(size>0){
                signature.setTextSize(size);
                String name="Muhammed Yusuf OLGUN";
                float width=signature.measureText(name);
                if(width>getWidth()*.93f)signature.setTextSize(size*getWidth()*.93f/width);
                c.drawText(name,cx,bottom+signature.getTextSize()*2.55f,signature);
            }
        }
    }
}
