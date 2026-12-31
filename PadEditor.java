package io.github.jsonderulo.chameleonland;

import android.app.*;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import java.util.*;

public class PadEditor extends Activity {
    Shelf shelf;
    String card;
    Editor editor;
    Bundle edits;
    public void onCreate(Bundle saved){
        super.onCreate(saved);
        shelf=new Shelf(this);card=getIntent().getStringExtra("card");
        if(card==null||shelf.model(card).isEmpty()){finish();return;}
        edits=saved==null?new Bundle():saved.getBundle("edits");
        setRequestedOrientation(shelf.orientation(card));
        editor=new Editor(this);
        shelf.display(this,editor,card);
        immersive();
    }
    public void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);state.putBundle("edits",edits);
    }
    void immersive(){getWindow().getDecorView().setSystemUiVisibility(5894);}
    public void onBackPressed(){options();}
    public boolean onKeyDown(int code,KeyEvent e){
        if(code==KeyEvent.KEYCODE_BUTTON_START||code==KeyEvent.KEYCODE_BUTTON_A||code==KeyEvent.KEYCODE_BUTTON_B){
            if(e.getRepeatCount()==0)options();
            return true;
        }
        return super.onKeyDown(code,e);
    }
    void options(){
        String key=editor.layoutKey(editor.getWidth(),editor.getHeight());
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(key.endsWith(".tall")?"Portrait controls":"Landscape controls")
            .setItems(new String[]{"Save and show controls","Keep editing","Reset this orientation","Discard changes"},(d,i)->{
                if(i==0){
                    android.content.SharedPreferences.Editor prefs=shelf.pref.edit().putBoolean(card+".pad",true);
                    for(String k:edits.keySet())prefs.putString(k,edits.getString(k));
                    prefs.apply();finish();
                }
                if(i==2){
                    edits.putString(key,"");editor.layoutButtons(editor.getWidth(),editor.getHeight());editor.invalidate();
                }
                if(i==3)finish();
            }).create();
        dialog.setOnDismissListener(d->immersive());dialog.show();
    }
    final class Editor extends TouchPad {
        int moving=-1;
        float dx,dy;
        PointF start;
        Editor(PadEditor c){super(c,c.shelf,c.card);setBackgroundColor(0xff203534);}
        String positions(int w,int h){return edits.getString(layoutKey(w,h),super.positions(w,h));}
        protected void onSizeChanged(int w,int h,int ow,int oh){
            moving=-1;mask=0;super.onSizeChanged(w,h,ow,oh);
        }
        protected void onDraw(Canvas c){
            int w=getWidth(),h=getHeight();
            float unit=Math.min(w/20f,h/13f);
            paint.setColor(0x2678ebc1);
            for(float x=w/2f%unit;x<w;x+=unit)for(float y=h/2f%unit;y<h;y+=unit)c.drawCircle(x,y,unit*.035f,paint);
            float y=h>w?h*.22f:h*.32f;
            paint.setTextAlign(Paint.Align.CENTER);paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setColor(Bench.MINT);paint.setTextSize(unit*.62f);
            c.drawText(h>w?"PORTRAIT":"LANDSCAPE",w/2f,y-unit,paint);
            paint.setColor(Color.WHITE);paint.setTextSize(unit*.85f);
            c.drawText("Drag a button to move it",w/2f,y,paint);
            paint.setTextSize(unit*.65f);
            c.drawText("Tap empty space to finish",w/2f,y+unit,paint);
            super.onDraw(c);
        }
        public boolean onTouchEvent(MotionEvent e){
            int action=e.getActionMasked(),w=getWidth(),h=getHeight();
            if(action==MotionEvent.ACTION_DOWN){
                float best=1.18f*r;
                for(Map.Entry<Integer,PointF> entry:buttons.entrySet()){
                    PointF p=entry.getValue();
                    float dist=(float)Math.hypot(e.getX()-p.x,e.getY()-p.y);
                    if(dist<best){moving=entry.getKey();start=p;best=dist;}
                }
                if(moving>=0){dx=start.x-e.getX();dy=start.y-e.getY();mask=1<<moving;invalidate();}
            }else if(moving<0){
                if(action==MotionEvent.ACTION_UP)options();
            }else if(action==MotionEvent.ACTION_MOVE){
                pos(moving,Math.max(r,Math.min(w-r,e.getX()+dx)),Math.max(r,Math.min(h-r,e.getY()+dy)));
                invalidate();
            }else if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP){
                PointF p=buttons.get(moving);
                if(action==MotionEvent.ACTION_CANCEL||!fits(moving,p.x,p.y))buttons.put(moving,start);
                else{
                    StringJoiner coords=new StringJoiner(",");
                    for(int i=0;i<16;i++){
                        PointF t=buttons.get(i);
                        coords.add(Float.toString(t.x/w)).add(Float.toString(t.y/h));
                    }
                    edits.putString(layoutKey(w,h),coords.toString());
                }
                moving=-1;mask=0;invalidate();
            }
            return true;
        }
    }
}
