package com.neonsurvivor.game;

import android.app.Activity;
import android.os.Bundle;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Random;

public class MainActivity extends Activity {
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);
        setContentView(new GameView(this));
    }

    static class Obj {
        float x,y,vx,vy,r,hp;
        int kind;
        Obj(float x,float y,float r,int kind){this.x=x;this.y=y;this.r=r;this.kind=kind;}
    }

    static class GameView extends View {
        final Paint p=new Paint(3);
        final Random random=new Random();
        final ArrayList<Obj> enemies=new ArrayList<>(), shots=new ArrayList<>(), hostile=new ArrayList<>(), shards=new ArrayList<>(), stars=new ArrayList<>();
        final ArrayList<Obj> particles=new ArrayList<>();
        final android.content.SharedPreferences prefs;
        float w=960,h=540, sx=1,sy=1,px=480,py=390, targetX=480,targetY=390;
        float time=0,spawn=0,fire=0,score=0,shake=0;
        int hp=5,wave=1,kills=0,level=1,best;
        boolean started=false,dead=false,paused=false,dragging=false,bossMade=false;
        long last=0;
        String banner="";
        float bannerTime=0;

        GameView(Context c){
            super(c); setLayerType(View.LAYER_TYPE_SOFTWARE,null);
            prefs=c.getSharedPreferences("neon_survivor",0); best=prefs.getInt("best",0);
            for(int i=0;i<90;i++){Obj s=new Obj(random.nextFloat()*w,random.nextFloat()*h,1+random.nextFloat()*2,0);s.vy=15+random.nextFloat()*35;stars.add(s);}
            setFocusable(true);
        }

        void reset(){
            enemies.clear();shots.clear();hostile.clear();shards.clear();particles.clear();
            px=480;py=390;targetX=px;targetY=py;hp=5;wave=1;kills=0;level=1;score=0;time=0;spawn=0;fire=0;bossMade=false;dead=false;paused=false;banner="";started=true;last=System.nanoTime();
        }
        void color(int c){p.setColor(c);p.setStyle(Paint.Style.FILL);p.setShader(null);p.clearShadowLayer();}
        void circle(Canvas c,float x,float y,float r,int col){color(col);c.drawCircle(x,y,r,p);}
        void text(Canvas c,String s,float x,float y,float size,int col,Paint.Align a){color(col);p.setTextSize(size);p.setTypeface(android.graphics.Typeface.create("sans-serif-medium",1));p.setTextAlign(a);c.drawText(s,x,y,p);}
        void line(Canvas c,float x,float y,float xx,float yy,int col,float sw){color(col);p.setStrokeWidth(sw);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,xx,yy,p);}
        void glow(Canvas c,float x,float y,float r,int col){color(col);p.setShadowLayer(18,0,0,col);c.drawCircle(x,y,r,p);p.clearShadowLayer();}
        @Override protected void onDraw(Canvas raw){
            super.onDraw(raw);
            sx=getWidth()/w;sy=getHeight()/h;
            raw.save();raw.scale(sx,sy);
            Canvas c=raw;
            c.drawColor(Color.rgb(5,8,22));
            drawBackground(c);
            if(started&&!dead&&!paused) update();
            drawWorld(c);
            if(!started) drawStart(c);
            else if(paused) drawPause(c);
            else if(dead) drawDead(c);
            raw.restore();
            postInvalidateDelayed(16);
        }
        void drawBackground(Canvas c){
            for(Obj s:stars){s.y+=s.vy*.016f;if(s.y>h){s.y=0;s.x=random.nextFloat()*w;}circle(c,s.x,s.y,s.r,0x557daaff);}
            color(0xff101b37);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);
            for(int x=0;x<w;x+=60)c.drawLine(x,0,x,h,p);
            for(int y=0;y<h;y+=60)c.drawLine(0,y,w,y,p);
            p.setStyle(Paint.Style.FILL);
            glow(c,px,py,95,0x1026d9ff);
        }
        void update(){
            long now=System.nanoTime();float dt=Math.min(.035f,(now-last)/1e9f);last=now;
            time+=dt;spawn-=dt;fire-=dt;if(bannerTime>0)bannerTime-=dt;if(shake>0)shake-=dt;
            px+=(targetX-px)*Math.min(1,dt*8);py+=(targetY-py)*Math.min(1,dt*8);
            px=Math.max(28,Math.min(w-28,px));py=Math.max(95,Math.min(h-30,py));
            if(spawn<=0 && enemies.size()<5+wave*2){spawn=Math.max(.28f,1.15f-wave*.055f);spawnEnemy();}
            if(wave%5==0&&!bossMade){spawnBoss();bossMade=true;}
            if(fire<=0){fire=Math.max(.12f,.32f-level*.025f);Obj nearest=null;float d=99999;for(Obj e:enemies){float z=dist(px,py,e.x,e.y);if(z<d){d=z;nearest=e;}}if(nearest!=null){Obj b=new Obj(px,py,5,0);float dx=nearest.x-px,dy=nearest.y-py,len=(float)Math.sqrt(dx*dx+dy*dy)+.01f;b.vx=dx/len*540;b.vy=dy/len*540;shots.add(b);}}
            move(shots,dt);move(hostile,dt);
            for(Obj e:enemies){float dx=px-e.x,dy=py-e.y,len=(float)Math.sqrt(dx*dx+dy*dy)+.01f;e.x+=dx/len*e.vx*dt;e.y+=dy/len*e.vx*dt;e.hp-=0;}
            for(Obj b:shots){for(Obj e:enemies){if(dist(b.x,b.y,e.x,e.y)<b.r+e.r){e.hp-=1;b.hp=-1;break;}}}
            Iterator<Obj> it=enemies.iterator();while(it.hasNext()){Obj e=it.next();if(e.hp<=0){it.remove();kills++;score+=e.kind==2?250:25;drop(e.x,e.y);burst(e.x,e.y,0xff35e8ff,8);if(e.kind==2){banner="BOSS DOWN";bannerTime=2.0f;wave++;bossMade=false;}}else if(dist(px,py,e.x,e.y)<e.r+17){hp--;e.hp=0;shake=.25f;burst(px,py,0xffff5577,12);if(hp<=0)finish();}}
            Iterator<Obj> hi=hostile.iterator();while(hi.hasNext()){Obj b=hi.next();if(dist(px,py,b.x,b.y)<b.r+14){hi.remove();hp--;shake=.2f;if(hp<=0)finish();}}
            Iterator<Obj> si=shards.iterator();while(si.hasNext()){Obj s=si.next();s.y+=s.vy*dt;if(dist(px,py,s.x,s.y)<s.r+20){si.remove();score+=50;hp=Math.min(5,hp+1);}}
            clean(shots);clean(hostile);
            for(Obj a:particles){a.x+=a.vx*dt;a.y+=a.vy*dt;a.hp-=dt;}
            Iterator<Obj> pit=particles.iterator();while(pit.hasNext()){if(pit.next().hp<=0)pit.remove();}
            if(kills>=wave*9 && enemies.isEmpty()){wave++;kills=0;banner="WAVE "+wave;bannerTime=1.8f;if(wave%5==0)bossMade=false;}
        }
        float dist(float a,float b,float x,float y){float dx=a-x,dy=b-y;return (float)Math.sqrt(dx*dx+dy*dy);}
        void move(ArrayList<Obj> list,float dt){for(Obj o:list){o.x+=o.vx*dt;o.y+=o.vy*dt;}}
        void clean(ArrayList<Obj> list){Iterator<Obj> it=list.iterator();while(it.hasNext()){Obj o=it.next();if(o.hp<0||o.x< -30||o.x>w+30||o.y< -30||o.y>h+30)it.remove();}}
        void spawnEnemy(){float x=random.nextBoolean()?-25:w+25,y=100+random.nextFloat()*(h-120);Obj e=new Obj(x,y,random.nextFloat()*5+13,1);e.vx=55+wave*5;e.hp=1+(wave/4);enemies.add(e);}
        void spawnBoss(){Obj e=new Obj(w/2,-50,34,2);e.vx=24+wave*2;e.hp=18+wave*3;enemies.add(e);banner="BOSS INCOMING";bannerTime=2;}
        void drop(float x,float y){Obj s=new Obj(x,y,7,0);s.vy=30;shards.add(s);}
        void burst(float x,float y,int col,int n){for(int i=0;i<n;i++){double a=random.nextDouble()*Math.PI*2;Obj z=new Obj(x,y,2,0);float v=40+random.nextFloat()*180;z.vx=(float)Math.cos(a)*v;z.vy=(float)Math.sin(a)*v;z.hp=.25f+random.nextFloat()*.45f;z.kind=col;particles.add(z);}}
        void finish(){dead=true;if(score>best){best=(int)score;prefs.edit().putInt("best",best).apply();}}
        void drawWorld(Canvas c){
            for(Obj s:shards){glow(c,s.x,s.y,s.r,0xff8cff8a);circle(c,s.x,s.y,s.r*.55f,Color.WHITE);}
            for(Obj e:enemies){int col=e.kind==2?0xffff4d8d:0xffff9b54;glow(c,e.x,e.y,e.r,col);circle(c,e.x,e.y,e.r*.68f,0xff10182d);circle(c,e.x,e.y,e.r*.28f,Color.WHITE);if(e.kind==2){color(0xff452039);c.drawRoundRect(new RectF(e.x-38,e.y-52,e.x+38,e.y-44),4,4,p);color(0xffff4d8d);c.drawRoundRect(new RectF(e.x-38,e.y-52,e.x-38+76*Math.max(0,e.hp/(18f+wave*3)),e.y-44),4,4,p);}}
            for(Obj b:shots){glow(c,b.x,b.y,5,0xff44efff);}
            for(Obj b:hostile){glow(c,b.x,b.y,6,0xffff527e);}
            for(Obj a:particles){circle(c,a.x,a.y,a.r,a.kind);}
            drawShip(c,px,py);
            drawHud(c);
            if(bannerTime>0)text(c,banner,w/2,145,28,0xff75f5ff,Paint.Align.CENTER);
        }
        void drawShip(Canvas c,float x,float y){
            glow(c,x,y,24,0xff20dfff);
            color(0xffeaffff);PathHelper.ship(c,p,x,y);
            line(c,x-7,y+16,x-13,y+28,0xff31dfff,4);line(c,x+7,y+16,x+13,y+28,0xff31dfff,4);
        }
        void drawHud(Canvas c){
            text(c,"NEON SURVIVOR",24,38,19,0xff73efff,Paint.Align.LEFT);
            text(c,"SCORE  "+(int)score,24,67,15,Color.WHITE,Paint.Align.LEFT);
            text(c,"WAVE  "+wave,24,91,14,0xffffc76b,Paint.Align.LEFT);
            for(int i=0;i<5;i++){color(i<hp?0xffff527e:0xff293149);c.drawRoundRect(new RectF(24+i*23,108,42+i*23,117),4,4,p);}
            text(c,"BEST "+best,w-24,38,14,0xffaab7d7,Paint.Align.RIGHT);
            color(0x553c537b);c.drawRoundRect(new RectF(w-70,58,w-20,106),12,12,p);
            text(c,"Ⅱ",w-45,91,25,Color.WHITE,Paint.Align.CENTER);
        }
        void drawStart(Canvas c){
            color(0x99060b20);c.drawRect(0,0,w,h,p);
            text(c,"NEON",w/2,170,68,0xff52eaff,Paint.Align.CENTER);
            text(c,"SURVIVOR",w/2,226,40,Color.WHITE,Paint.Align.CENTER);
            text(c,"DRAG TO FLY  •  AUTO FIRE  •  SURVIVE THE WAVES",w/2,275,16,0xffa8b7d7,Paint.Align.CENTER);
            color(0xff20c9e8);c.drawRoundRect(new RectF(w/2-112,320,w/2+112,378),18,18,p);
            text(c,"TAP TO PLAY",w/2,357,19,0xff061322,Paint.Align.CENTER);
            text(c,"BEST SCORE  "+best,w/2,420,14,0xff91a4c9,Paint.Align.CENTER);
        }
        void drawPause(Canvas c){color(0xbb050a1c);c.drawRect(0,0,w,h,p);text(c,"PAUSED",w/2,230,48,Color.WHITE,Paint.Align.CENTER);text(c,"TAP TO RESUME",w/2,285,18,0xff62eaff,Paint.Align.CENTER);}
        void drawDead(Canvas c){color(0xcc080b20);c.drawRect(0,0,w,h,p);text(c,"SHIP LOST",w/2,205,48,0xffff638e,Paint.Align.CENTER);text(c,"SCORE  "+(int)score+"     BEST  "+best,w/2,260,20,Color.WHITE,Paint.Align.CENTER);text(c,"TAP TO TRY AGAIN",w/2,330,18,0xff6ceeff,Paint.Align.CENTER);}
        @Override public boolean onTouchEvent(MotionEvent e){
            float x=e.getX()/Math.max(.001f,sx),y=e.getY()/Math.max(.001f,sy);
            if(e.getAction()==MotionEvent.ACTION_DOWN){
                if(!started){reset();return true;}
                if(dead){reset();return true;}
                if(paused){paused=false;last=System.nanoTime();return true;}
                if(x>w-95&&y<120){paused=true;return true;}
                dragging=true;targetX=x;targetY=y;return true;
            }
            if(e.getAction()==MotionEvent.ACTION_MOVE&&dragging){targetX=x;targetY=y;return true;}
            if(e.getAction()==MotionEvent.ACTION_UP){dragging=false;return true;}
            return true;
        }
    }
    static class PathHelper {
        static void ship(Canvas c,Paint p,float x,float y){
            p.setColor(Color.WHITE);p.setStyle(Paint.Style.FILL);p.setShadowLayer(8,0,0,0xff43eaff);
            android.graphics.Path path=new android.graphics.Path();path.moveTo(x,y-23);path.lineTo(x+16,y+17);path.lineTo(x,y+10);path.lineTo(x-16,y+17);path.close();c.drawPath(path,p);p.clearShadowLayer();
            p.setColor(0xff24dfff);c.drawCircle(x,y+1,4,p);
        }
    }
}
