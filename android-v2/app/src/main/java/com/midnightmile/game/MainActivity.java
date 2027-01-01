package com.midnightmile.game;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.MotionEvent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Color;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.content.Context;
import android.view.Window;
import android.view.WindowManager;
import java.util.Random;

public class MainActivity extends Activity {
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);
        setContentView(new GameView(this));
    }

    static class GameView extends View {
        Paint p = new Paint(3);
        Random rng = new Random(7);
        float carX=0, speed=0, roadScroll=0, playerY=0;
        boolean left,right,gas,brake,started=false,paused=false,gameOver=false;
        int score=0, deliveries=0, health=3, tick=0;
        float[] trafficX=new float[5], trafficY=new float[5];
        float[] packageX={-0.62f,0.55f,-0.2f,0.72f,-0.7f,0.15f};
        float[] packageY={-650,-1250,-1900,-2550,-3300,-4050};
        long last=System.currentTimeMillis();
        float W,H,scale;
        GameView(Context c){super(c); setFocusable(true); for(int i=0;i<5;i++){trafficX[i]=(rng.nextFloat()-.5f)*1.2f;trafficY[i]=-i*420-300;}}
        void color(Canvas c,int col){p.setColor(col);p.setStyle(Paint.Style.FILL);}
        void rect(Canvas c,float l,float t,float r,float b,int col){color(c,col);c.drawRect(l,t,r,b,p);}
        void text(Canvas c,String s,float x,float y,float size,int col){color(c,col);p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextSize(size);c.drawText(s,x,y,p);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c); W=getWidth();H=getHeight();scale=Math.min(W/900f,H/500f);
            long now=System.currentTimeMillis(); float dt=Math.min(.04f,(now-last)/1000f);last=now;
            if(started&&!paused&&!gameOver) update(dt);
            c.save();c.scale(W/900f,H/500f);
            rect(c,0,0,900,500,Color.rgb(12,19,25));
            for(int i=0;i<14;i++){float y=((i*90+roadScroll)%630)-90;rect(c,0,y,190,y+45,Color.rgb(21,35,37));rect(c,710,y,900,y+45,Color.rgb(21,35,37));}
            rect(c,190,0,710,500,Color.rgb(42,47,51));rect(c,205,0,695,500,Color.rgb(51,57,61));
            rect(c,190,0,198,500,Color.rgb(224,178,74));rect(c,702,0,710,500,Color.rgb(224,178,74));
            for(int i=0;i<9;i++){float y=((i*85+roadScroll)%570)-70;rect(c,447,y,453,y+42,Color.rgb(205,205,185));}
            for(int i=0;i<5;i++){float x=450+trafficX[i]*205;float y=trafficY[i];drawCar(c,x,y,Color.rgb(176,75,67),false);}
            for(int i=0;i<packageY.length;i++)if(packageY[i]>-100&&packageY[i]<560){float x=450+packageX[i]*205;color(c,Color.rgb(255,198,75));c.drawRoundRect(x-12,packageY[i]-12,x+12,packageY[i]+12,5,5,p);text(c,"$",x-5,packageY[i]+5,15,Color.BLACK);}
            drawCar(c,450+carX*205,390,Color.rgb(64,165,220),true);
            rect(c,20,18,300,88,0xCC101820);text(c,"MIDNIGHT MILE  /  V2",35,43,18,Color.WHITE);text(c,"CASH  $"+score+"     DELIVERIES  "+deliveries+"/6",35,70,15,Color.rgb(255,210,120));
            rect(c,600,18,880,50,0xCC101820);text(c,"SPEED  "+(int)(speed*100)+" km/h     CONDITION  "+health,615,40,15,Color.WHITE);
            if(!started){overlay(c,"MIDNIGHT MILE","Tap START to drive through the city");button(c,390,315,510,365,"START");}
            if(paused)overlay(c,"PAUSED","Tap RESUME");
            if(gameOver)overlay(c,"SHIFT COMPLETE","Deliveries: "+deliveries+"   Cash: $"+score);
            controls(c);
            c.restore(); postInvalidateDelayed(16);
        }
        void drawCar(Canvas c,float x,float y,int col,boolean player){color(c,Color.rgb(8,10,12));c.drawRoundRect(x-21,y-34,x+21,y+34,9,9,p);color(c,col);c.drawRoundRect(x-17,y-31,x+17,y+31,8,8,p);rect(c,x-13,y-22,x+13,y-8,Color.rgb(150,205,220));rect(c,x-13,y+12,x+13,y+24,Color.rgb(25,38,48));rect(c,x-20,y-23,x-16,y-12,Color.rgb(245,220,140));rect(c,x+16,y-23,x+20,y-12,Color.rgb(245,220,140));}
        void update(float dt){
            tick++; if(left)carX-=2.0f*dt;if(right)carX+=2.0f*dt;carX=Math.max(-.86f,Math.min(.86f,carX));
            if(gas)speed=Math.min(1,speed+1.5f*dt);else speed=Math.max(.25f,speed-.25f*dt);if(brake)speed=Math.max(0,speed-2.2f*dt);
            roadScroll=(roadScroll+speed*360*dt)%630;
            for(int i=0;i<5;i++){trafficY[i]+=speed*300*dt;if(trafficY[i]>570){trafficY[i]=-rng.nextInt(900)-250;trafficX[i]=(rng.nextFloat()-.5f)*1.25f;}float tx=450+trafficX[i]*205;if(Math.abs(tx-(450+carX*205))<34&&Math.abs(trafficY[i]-390)<48){health--;trafficY[i]=-800;if(health<=0)gameOver=true;}}
            for(int i=0;i<packageY.length;i++){packageY[i]+=speed*300*dt;if(packageY[i]>350&&packageY[i]<440&&Math.abs((450+packageX[i]*205)-(450+carX*205))<48){packageY[i]=9999;deliveries++;score+=100;if(deliveries>=6)gameOver=true;}}
        }
        void button(Canvas c,float l,float t,float r,float b,String s){color(c,0xDD243744);c.drawRoundRect(l,t,r,b,12,12,p);text(c,s,l+22,t+32,19,Color.WHITE);}
        void overlay(Canvas c,String a,String b){rect(c,0,0,900,500,0xAA081018);text(c,a,285,220,34,Color.WHITE);text(c,b,245,260,18,Color.LTGRAY);}
        void controls(Canvas c){button(c,25,410,115,475,"LEFT");button(c,125,410,215,475,"RIGHT");button(c,685,410,775,475,"BRAKE");button(c,785,410,875,475,"GAS");}
        @Override public boolean onTouchEvent(MotionEvent e){
            float x=e.getX()*900/getWidth(),y=e.getY()*500/getHeight();int a=e.getActionMasked();
            if(a==MotionEvent.ACTION_DOWN||a==MotionEvent.ACTION_POINTER_DOWN){
                if(!started){started=true;return true;}if(paused){paused=false;return true;}
                if(y>400){if(x<120)left=true;else if(x<230)right=true;else if(x<780)brake=true;else gas=true;}else if(x>820&&y<80)paused=true;
            } else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_POINTER_UP||a==MotionEvent.ACTION_CANCEL){left=right=gas=brake=false;}
            return true;
        }
    }
}
