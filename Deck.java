package io.github.jsonderulo.chameleonland;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.*;

final class Deck extends View {
    final Paint p=new Paint(3);
    final String model,label;
    Bitmap photo;
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        if(form==0&&photo==null)HardwarePhotos.load(this);
    }
    int form,color;
    String bounds;
    Deck(Context c,String model,String label){super(c);this.model=model;this.label=label;}
    static String resolution(String name){return name.equals(Overlay.MINI)?"1280 × 720":name.startsWith("RG34")?"720 × 480":name.equals("RGCUBEXX")||Shelf.hardware(name).equals(Overlay.RGB)?"720 × 720":"640 × 480";}
    void box(Canvas c,float x,float y,float w,float h,float r,int color){
        p.setColor(color);c.drawRoundRect(x,y,x+w,y+h,r,r,p);
    }
    void disc(Canvas c,float x,float y,float r,int color){
        p.setColor(color);c.drawCircle(x,y,r,p);
    }
    void type(Canvas c,float x,float y,float size,String t,int color){
        p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);p.setColor(color);c.drawText(t,x,y,p);
    }
    protected void onDraw(Canvas c){
        if(form==0&&photo!=null){
            float scale=Math.min((getWidth()-4f)/photo.getWidth(),(getHeight()-4f)/photo.getHeight());
            if(scale<=0)return;
            float x=(getWidth()-photo.getWidth()*scale)/2,y=(getHeight()-photo.getHeight()*scale)/2;
            p.setFilterBitmap(true);
            c.drawBitmap(photo,null,new RectF(x,y,getWidth()-x,getHeight()-y),p);
            return;
        }
        if(form==0){
            float scale=Math.min(getWidth()/44f,getHeight()/53f)*.65f;
            c.translate((getWidth()-44*scale)/2,(getHeight()-53*scale)/2);
            c.scale(scale,scale);
            Bench.Chip.drawCard(c,p,Bench.RED);
            return;
        }
        boolean flip=model.endsWith("SP")||model.equals(Overlay.FLIP)||model.equals(Overlay.SPRUCE),vertical=model.endsWith("V")||model.endsWith("PLUS")||model.endsWith("2024");
        if(Overlay.mini(model))vertical=true;
        if(form!=0){flip=form==3;vertical=form==2;}
        float width=vertical||flip?156:352,height=vertical||flip?246:170;
        float scale=Math.min(getWidth()/width,getHeight()/height);
        c.translate((getWidth()-width*scale)/2,(getHeight()-height*scale)/2);c.scale(scale,scale);
        int ink=Bench.INK;
        box(c,3,8,width-6,height-8,23,0xffa0aa9e);
        box(c,3,3,width-6,height-9,23,0xff596c69);
        p.setShader(new LinearGradient(0,0,width,height,new int[]{0xff4e6362,0xffce6786,0xff4f95bc,0xfff0d298}[color],new int[]{0xff19282b,0xff742c55,0xff163152,0xffa77c4e}[color],Shader.TileMode.CLAMP));
        box(c,3,0,width-6,height-12,23,Color.WHITE);p.setShader(null);
        float mid=width/2,sw=width>200?172:128,sh=width>200?132:102;
        String[] dims=(bounds==null?resolution(model):bounds).split(" × ");
        float ratio=Float.parseFloat(dims[0])/Float.parseFloat(dims[1]);
        float areaW=Math.min(sw-18,(sh-21)*ratio),areaH=areaW/ratio;
        float screenTop=21+(sh-21-areaH)/2;
        box(c,mid-sw/2,12,sw,sh,9,0xff101719);
        box(c,mid-areaW/2,screenTop,areaW,areaH,4,0xff243635);
        float font=Math.min(sw/10,areaW/5.6f);
        type(c,mid,screenTop+areaH/2,font,label==null?"NO CARD":Overlay.supported(model)?Overlay.title(model):"muOS",label==null?0xff98aaa4:Bench.MINT);
        type(c,mid,screenTop+areaH/2+Math.min(16,areaH*.34f),Math.min(9,font*.8f),label==null||Overlay.supported(model)?"SD1":"SUPERNOVA",0xff98aaa4);
        if(flip)box(c,6,119,width-12,9,4,0xff172426);
        float y=width>200?66:168,x=width>200?48:39;
        disc(c,x,y,28,0xff202d30);
        box(c,x-8,y-23,16,46,3,0xff0e1517);box(c,x-23,y-8,46,16,3,0xff0e1517);
        float right=width-x;
        for(int i=0;i<4;i++){
            float bx=right+new float[]{18,0,0,-18}[i],by=y+new float[]{0,18,-18,0}[i];
            disc(c,bx,by+2,11,0xff121a1d);disc(c,bx,by,10,i==0?Bench.RED:0xff607373);
            type(c,bx,by+3,9,"ABXY".substring(i,i+1),Color.WHITE);
        }
        if(width>200&&!model.startsWith("RG28")&&!model.startsWith("RG34")){
            for(float a:new float[]{x,right}){disc(c,a,122,20,0xff101719);disc(c,a,120,15,0xff455350);disc(c,a,120,12,0xff293432);}
        }
        if(width<200){box(c,49,209,22,6,3,ink);box(c,85,209,22,6,3,ink);}
        disc(c,width-26,22,3,label==null?0xff83918a:Bench.MINT);
    }
}

class TouchPad extends View{
    final Player game;
    final Shelf shelf;
    final String card;
    final Paint paint=new Paint(3);
    final Map<Integer,PointF> buttons=new LinkedHashMap<>();
    float r;
    int mask;
    final String[] labels={"B","Y","−","+","▲","▼","◀","▶","A","X","L","R","L2","R2","F","⋯"};
    TouchPad(Player c){this(c,c.shelf,c.unit);}
    TouchPad(Context c,Shelf shelf,String card){
        super(c);game=c instanceof Player?(Player)c:null;
        this.shelf=shelf;this.card=card;setContentDescription("Touch controller");
    }
    int setting(String key){return shelf.pref.getInt(card+"."+key,1);}
    String layoutKey(int w,int h){return card+(h>w?".tall":".wide");}
    String positions(int w,int h){return shelf.pref.getString(layoutKey(w,h),"");}
    void pos(int id,float x,float y){buttons.put(id,new PointF(x,y));}
    protected void onSizeChanged(int w,int h,int ow,int oh){layoutButtons(w,h);}
    void layoutButtons(int w,int h){
        buttons.clear();
        boolean tall=h>w;
        float factor=new float[]{.78f,.9f,1f}[setting("size")];
        r=Math.min(w/15.5f,h/(tall?28:13f))*factor;
        float x=3.6f*r,y=h-(tall?7.2f:4.9f)*r,a=2.05f*r;
        pos(4,x,y-a);pos(5,x,y+a);pos(6,x-a,y);pos(7,x+a,y);
        pos(8,w-x+a,y);pos(0,w-x,y+a);pos(9,w-x,y-a);pos(1,w-x-a,y);
        float sy=tall?y-5*r:r*1.4f;
        pos(10,1.6f*r,sy);pos(12,4*r,sy);pos(11,w-1.6f*r,sy);pos(13,w-4*r,sy);
        for(int i=0;i<4;i++)pos(new int[]{2,14,15,3}[i],w/2f+(i-1.5f)*2.25f*r,h-1.25f*r);
        String[] coords=positions(w,h).split(",");
        if(coords.length==32){
            for(int i=0;i<16;i++){
                float px=Float.parseFloat(coords[i*2])*w;
                float py=Float.parseFloat(coords[i*2+1])*h;
                r=Math.min(r,Math.min(Math.min(px,w-px),Math.min(py,h-py)));
                pos(i,px,py);
            }
            for(int i=0;i<16;i++){
                PointF p=buttons.get(i);
                for(int j=0;j<i;j++){
                    PointF q=buttons.get(j);
                    r=Math.min(r,(float)Math.hypot(p.x-q.x,p.y-q.y)/2);
                }
            }
        }
    }
    boolean fits(int id,float x,float y){
        for(Map.Entry<Integer,PointF> e:buttons.entrySet()){
            PointF t=e.getValue();
            if(e.getKey()!=id&&Math.hypot(t.x-x,t.y-y)<1.98*r)return false;
        }
        return true;
    }
    protected void onDraw(Canvas c){
        int alpha=new int[]{90,155,230}[setting("alpha")];
        paint.setTypeface(Typeface.DEFAULT_BOLD);paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(r*.8f);
        for(Map.Entry<Integer,PointF> entry:buttons.entrySet()){
            int id=entry.getKey();PointF t=entry.getValue();
            paint.setColor((mask&(1<<id))!=0?Bench.RED:Bench.INK);paint.setAlpha(alpha);
            c.drawCircle(t.x,t.y,r,paint);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2);paint.setColor(0xaaffffff);
            c.drawCircle(t.x,t.y,r,paint);paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);c.drawText(labels[id],t.x,t.y+r*.27f,paint);
        }
    }
    public boolean onTouchEvent(MotionEvent e){
        int a=e.getActionMasked(),next=0;
        for(int i=0;i<e.getPointerCount()&&a!=1&&a!=3;i++){
            if(a==6&&i==e.getActionIndex())continue;
            float best=r*1.32f;int found=-1;
            for(Map.Entry<Integer,PointF> entry:buttons.entrySet()){
                PointF t=entry.getValue();float d=(float)Math.hypot(e.getX(i)-t.x,e.getY(i)-t.y);
                if(d<best){found=entry.getKey();best=d;}
            }
            if(found>=0)next|=1<<found;
        }
        if(a==0&&next==0)return false;
        if((next&32768)!=0){game.controls();next=0;}
        for(int i=0;i<15;i++)if(((mask^next)&(1<<i))!=0)game.input(i,(next&(1<<i))!=0);
        mask=next;invalidate();return true;
    }
}
