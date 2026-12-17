package com.olgun.yuz;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Black OLED-friendly tiles, with only the charged outlines illuminated. */
public final class ChargeView extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outline=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arc=new RectF();
    private final Path partial=new Path();
    private final PathMeasure measure=new PathMeasure();
    private TileGeometry.Layout layout;
    private Path[] outlines=new Path[0];
    private float[] lengths=new float[0];
    private Shader outerGlow,outerRing,innerRim,centerShade,textShade;
    private float textBaseline;
    private int level=0;
    private String percentText="%0";
    private float fill=0;
    private boolean assigned;
    private ValueAnimator animator;

    public ChargeView(Context context) {
        super(context);
        setBackgroundColor(Color.BLACK);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        outline.setStyle(Paint.Style.STROKE);
        outline.setStrokeJoin(Paint.Join.ROUND);
        outline.setStrokeCap(Paint.Cap.ROUND);
        outline.setColor(0xff4aff77);
        textPaint.setTypeface(Typeface.create("sans-serif-black",Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setLevel(int next, boolean animate) {
        next=Math.max(0,Math.min(100,next));
        if (assigned && next==level) return;
        boolean canAnimate=assigned && animate && isShown() && getWindowVisibility()==VISIBLE;
        assigned=true;
        level=next;
        percentText="%"+level;
        if(animator!=null) { animator.cancel(); animator=null; }
        if(canAnimate) {
            // Only one short animation when the reported percentage changes.
            animator=ValueAnimator.ofFloat(fill,next);
            animator.setDuration(260);
            animator.setInterpolator(new DecelerateInterpolator());
            animator.addUpdateListener(a->{fill=(float)a.getAnimatedValue(); invalidate();});
            animator.start();
        } else { fill=next; invalidate(); }
        setContentDescription("Şarj yüzde "+next);
    }

    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){
        layout=TileGeometry.create(w,h);
        float r=layout.radius();
        if(r<=0) { outlines=new Path[0]; lengths=new float[0]; return; }
        float s=Math.min(w,h);
        float density=getResources().getDisplayMetrics().density;
        // Hairline stroke; black interiors stay completely unpainted.
        outline.setStrokeWidth(Math.max(1f,Math.min(density*1.05f,s*.0032f)));
        float gap=s*.0095f;
        outlines=new Path[layout.cells().size()];
        lengths=new float[outlines.length];
        for(int i=0;i<outlines.length;i++){
            TileGeometry.Cell cell=layout.cells().get(i);
            float inset=Math.min(gap*.5f,Math.min(cell.right()-cell.left(),cell.bottom()-cell.top())*.13f);
            float l=cell.left()+inset, rt=cell.right()-inset;
            float t=cell.top()+inset, b=cell.bottom()-inset;
            float corner=Math.max(0f,Math.min(density*1.25f,Math.min(rt-l,b-t)*.08f));
            Path path=new Path();
            path.addRoundRect(l,t,rt,b,corner,corner,Path.Direction.CW);
            outlines[i]=path;
            measure.setPath(path,true);
            lengths[i]=measure.getLength();
        }
        float x=layout.cx(),y=layout.cy();
        // Create shaders only when the size changes, not on each animation frame.
        outerGlow=new RadialGradient(x,y,r*1.085f,
                new int[]{0xff020704,0xff092316,0xff07331b,Color.BLACK},
                new float[]{0,.76f,.92f,1},Shader.TileMode.CLAMP);
        outerRing=vertical(y-r,y+r,0xffc1ffd0,0xff126434);
        innerRim=vertical(y-r*.93f,y+r*.93f,0xff197d43,0xff03130a);
        centerShade=new RadialGradient(x-r*.18f,y-r*.22f,r*.99f,
                new int[]{0xff173326,0xff060d09,0xff000302},new float[]{0,.67f,1},Shader.TileMode.CLAMP);
        arc.set(x-r*.91f,y-r*.91f,x+r*.91f,y+r*.91f);
        textPaint.setTextSize(r*.70f);
        float maxWidth=textPaint.measureText("%100");
        if(maxWidth>r*1.56f)textPaint.setTextSize(textPaint.getTextSize()*(r*1.56f/maxWidth));
        Paint.FontMetrics fm=textPaint.getFontMetrics();
        textBaseline=y-(fm.ascent+fm.descent)/2;
        textShade=vertical(textBaseline+fm.ascent,textBaseline+fm.descent,0xffc2ffd1,0xff39e76b);
    }

    private Shader vertical(float y1,float y2,int top,int bottom){
        return new LinearGradient(0,y1,0,y2,top,bottom,Shader.TileMode.CLAMP);
    }
    private void circle(Canvas c,float x,float y,float radius,Shader shader){
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.WHITE);
        p.setShader(shader);
        c.drawCircle(x,y,radius,p);
    }

    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        if(layout==null || layout.radius()<=0) return;
        // Draw only the reported number of charged tiles; never paint or fill an
        // uncharged tile. The black background is the interior of ALL tiles.
        int completed=Math.min(outlines.length,Math.max(0,(int)fill));
        for(int i=0;i<completed;i++) c.drawPath(outlines[i],outline);
        if(completed<outlines.length && fill>completed) {
            // The next frame traces into existence along its thin perimeter.
            partial.reset();
            measure.setPath(outlines[completed],true);
            measure.getSegment(0,lengths[completed]*(fill-completed),partial,true);
            c.drawPath(partial,outline);
        }
        float x=layout.cx(),y=layout.cy(),r=layout.radius();
        circle(c,x,y,r*1.085f,outerGlow);
        circle(c,x,y,r,outerRing);
        circle(c,x,y,r*.948f,innerRim);
        circle(c,x,y,r*.888f,centerShade);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(r*.025f);
        p.setColor(0xff3c8053);
        c.drawCircle(x,y,r*.908f,p);
        p.setStrokeWidth(r*.043f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xff59f77e);
        if(fill>0)c.drawArc(arc,-90,fill*3.6f,false,p);
        p.setStrokeCap(Paint.Cap.BUTT);
        textPaint.setShader(null);
        textPaint.setColor(0xff07351b);
        c.drawText(percentText,x,textBaseline+r*.024f,textPaint);
        textPaint.setColor(Color.WHITE);
        textPaint.setShader(textShade);
        c.drawText(percentText,x,textBaseline,textPaint);
    }

    @Override protected void onDetachedFromWindow(){
        if(animator!=null){animator.cancel();animator=null;}
        fill=level;
        super.onDetachedFromWindow();
    }
}
