package com.olgun.yuz;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Static AMOLED-friendly canvas; animates only when the battery level changes. */
public final class ChargeView extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect=new RectF();
    private TileGeometry.Layout layout;
    private int level=0;
    private float fill=0;
    private boolean assigned;
    private ValueAnimator animator;
    public ChargeView(Context context) {
        super(context);
        setBackgroundColor(Color.BLACK);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
    public void setLevel(int next, boolean animate) {
        next=Math.max(0,Math.min(100,next));
        if (assigned && next==level) return;
        boolean canAnimate=assigned && animate && isShown() && getWindowVisibility()==VISIBLE;
        assigned=true; level=next;
        if(animator!=null) animator.cancel();
        if(canAnimate) {
            animator=ValueAnimator.ofFloat(fill,next);
            animator.setDuration(600);
            animator.setInterpolator(new DecelerateInterpolator());
            animator.addUpdateListener(a->{fill=(float)a.getAnimatedValue(); invalidate();});
            animator.start();
        } else { fill=next; invalidate(); }
        setContentDescription("Şarj yüzde "+next);
    }
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){
        layout=TileGeometry.create(w,h);
    }
    private int color(int a,int b,float t){
        t=Math.max(0,Math.min(1,t));
        return Color.rgb(Math.round(Color.red(a)+(Color.red(b)-Color.red(a))*t),
                Math.round(Color.green(a)+(Color.green(b)-Color.green(a))*t),
                Math.round(Color.blue(a)+(Color.blue(b)-Color.blue(a))*t));
    }
    private void flat(int col){ p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(col); }
    private void gradient(float y1,float y2,int top,int end) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.WHITE);
        p.setShader(new LinearGradient(0,y1,0,y2,top,end,Shader.TileMode.CLAMP));
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        if(layout==null || layout.radius()<=0) return;
        float s=Math.min(getWidth(),getHeight());
        float gap=s*.0095f;
        int i=0;
        for(TileGeometry.Cell cell:layout.cells()){
            float amount=Math.max(0,Math.min(1,fill-i++));
            float inset=Math.min(gap*.5f,Math.min(cell.right()-cell.left(),cell.bottom()-cell.top())*.13f);
            float l=cell.left()+inset,r=cell.right()-inset,t=cell.top()+inset,b=cell.bottom()-inset;
            float bevel=Math.min((b-t)*.17f,(r-l)*.13f);
            float round=Math.min(s*.0055f,bevel);
            rect.set(l,t,r,b);
            flat(color(0xff101915,0xff075525,amount));
            c.drawRoundRect(rect,round,round,p);
            rect.set(l+bevel*.42f,t+bevel*.42f,r-bevel*.42f,b-bevel);
            gradient(rect.top,rect.bottom,color(0xff26332d,0xff7aff9b,amount),
                     color(0xff101913,0xff179d46,amount));
            c.drawRoundRect(rect,round,round,p);
            // The upper edge is specular; lower face is recessed for cuboid depth.
            flat(color(0xff38443b,0xff9bffac,amount));
            c.drawRoundRect(l+bevel*.75f,t+bevel*.45f,r-bevel*.75f,t+bevel*.95f,round*.45f,round*.45f,p);
            flat(color(0xff090f0b,0xff033d18,amount));
            c.drawRoundRect(l+bevel*.4f,b-bevel*.7f,r-bevel*.4f,b-bevel*.22f,round*.5f,round*.5f,p);
        }
        float x=layout.cx(),y=layout.cy(),r=layout.radius();
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.WHITE);
        p.setShader(new RadialGradient(x,y,r*1.085f,
                new int[]{0xff020704,0xff092316,0xff07331b,0xff000000},
                new float[]{0,.76f,.92f,1},Shader.TileMode.CLAMP));
        c.drawCircle(x,y,r*1.085f,p);
        gradient(y-r,y+r,0xffc1ffd0,0xff126434);
        c.drawCircle(x,y,r,p);
        gradient(y-r*.93f,y+r*.93f,0xff197d43,0xff03130a);
        c.drawCircle(x,y,r*.948f,p);
        p.setColor(Color.WHITE);
        p.setShader(new RadialGradient(x-r*.18f,y-r*.22f,r*.99f,
                new int[]{0xff173326,0xff060d09,0xff000302},new float[]{0,.67f,1},Shader.TileMode.CLAMP));
        c.drawCircle(x,y,r*.888f,p);
        // Thin highlight line and progress ring.
        p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(r*.025f);
        p.setColor(0xff3c8053);
        c.drawCircle(x,y,r*.908f,p);
        p.setStrokeWidth(r*.043f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xff59f77e);
        rect.set(x-r*.91f,y-r*.91f,x+r*.91f,y+r*.91f);
        if(fill>0)c.drawArc(rect,-90,fill*3.6f,false,p);
        p.setStrokeCap(Paint.Cap.BUTT);
        String text="%"+level;
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(Typeface.create("sans-serif-black",Typeface.BOLD));
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(r*.70f);
        float tw=p.measureText(text);
        if(tw>r*1.56f)p.setTextSize(p.getTextSize()*(r*1.56f/tw));
        Paint.FontMetrics fm=p.getFontMetrics();
        float base=y-(fm.ascent+fm.descent)/2;
        p.setShader(null);
        p.setColor(0xff07351b);
        c.drawText(text,x,base+r*.024f,p);
        gradient(base+fm.ascent,base+fm.descent,0xffc2ffd1,0xff39e76b);
        c.drawText(text,x,base,p);
        p.setShader(null);
    }
    @Override protected void onDetachedFromWindow(){
        if(animator!=null){animator.cancel();animator=null;}
        fill=level;
        super.onDetachedFromWindow();
    }
}
