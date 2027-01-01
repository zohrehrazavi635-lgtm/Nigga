import json, math, random, sys
from pathlib import Path
import pygame

pygame.init()
pygame.display.set_caption("MIDNIGHT MILE: City Courier")
WIDTH, HEIGHT, FPS = 1280, 720, 60
WORLD_W, WORLD_H, GRID, ROAD = 3000, 2500, 500, 150
ROAD_X = [250 + GRID * i for i in range(6)]
ROAD_Y = [250 + GRID * i for i in range(5)]
SCREEN = pygame.display.set_mode((WIDTH, HEIGHT), pygame.RESIZABLE)
CLOCK = pygame.time.Clock()
SAVE_PATH = Path.home() / ".midnight_mile_save.json"
C = {"ground":(21,35,43),"road":(37,48,60),"edge":(58,72,83),"building":(48,65,78),
     "top":(61,82,94),"neon":(64,220,220),"gold":(255,196,92),"white":(237,245,247),
     "muted":(151,171,183)}
FONT = pygame.font.SysFont("segoeui",20)
SMALL = pygame.font.SysFont("segoeui",15)
BIG = pygame.font.SysFont("segoeui",56,bold=True)
MED = pygame.font.SysFont("segoeui",28,bold=True)

def clamp(v,a,b): return max(a,min(b,v))
def draw_text(s,value,font,color,pos,anchor="topleft"):
    img=font.render(str(value),True,color); r=img.get_rect(); setattr(r,anchor,pos); s.blit(img,r)
def load_save():
    try: return json.loads(SAVE_PATH.read_text(encoding="utf-8"))
    except Exception: return {"best_cash":0,"deliveries":0}
def save_game(data):
    try: SAVE_PATH.write_text(json.dumps(data),encoding="utf-8")
    except Exception: pass

def make_buildings():
    rng=random.Random(41); out=[]
    for ix in range(5):
        for iy in range(4):
            l=ROAD_X[ix]+ROAD//2+18; r=ROAD_X[ix+1]-ROAD//2-18
            t=ROAD_Y[iy]+ROAD//2+18; b=ROAD_Y[iy+1]-ROAD//2-18
            w,h=r-l,b-t
            if rng.random()<.45: out.append(pygame.Rect(l+12,t+12,w-24,h-24))
            else:
                gap=18; bw=(w-gap*3)//2; bh=(h-gap*3)//2
                out += [pygame.Rect(l+gap,t+gap,bw,bh),
                        pygame.Rect(l+gap*2+bw,t+gap,bw,bh),
                        pygame.Rect(l+gap,t+gap*2+bh,bw,bh),
                        pygame.Rect(l+gap*2+bw,t+gap*2+bh,bw,bh)]
    return out
BUILDINGS=make_buildings()
POINTS=[(750,250),(1250,750),(2250,750),(2750,1750),(1750,2250),(250,1750),
        (1250,1250),(2250,2250),(750,1750),(2750,250),(1750,1250),(250,2250)]
NAMES=["Old Harbor","Neon Market","East Gardens","Skyline Depot","South Station","Riverside",
       "Central Plaza","Hilltop Arcade","West Quarter","Airport Road","Museum District","Night Pier"]
MISSIONS=[(POINTS[i],POINTS[i+1]) for i in range(0,12,2)]

def car_surface(color):
    s=pygame.Surface((58,32),pygame.SRCALPHA)
    pygame.draw.rect(s,(0,0,0,90),(4,5,52,26),border_radius=8)
    pygame.draw.rect(s,color,(2,2,54,28),border_radius=8)
    pygame.draw.rect(s,(20,35,49),(18,5,22,22),border_radius=5)
    pygame.draw.rect(s,(180,220,226),(20,7,8,18),border_radius=2)
    pygame.draw.rect(s,(180,220,226),(31,7,7,18),border_radius=2)
    pygame.draw.rect(s,(255,240,190),(51,7,4,5),border_radius=1)
    pygame.draw.rect(s,(255,240,190),(51,20,4,5),border_radius=1)
    return s

class Traffic:
    def __init__(self,pos,axis,direction,color,speed):
        self.pos=pygame.Vector2(pos); self.axis=axis; self.direction=direction
        self.angle=0 if axis=="x" else 90; self.speed=speed; self.color=color
    def update(self,dt):
        if self.axis=="x":
            self.pos.x+=self.speed*self.direction*dt
            if self.pos.x<80: self.pos.x=WORLD_W-80
            if self.pos.x>WORLD_W-80: self.pos.x=80
        else:
            self.pos.y+=self.speed*self.direction*dt
            if self.pos.y<80: self.pos.y=WORLD_H-80
            if self.pos.y>WORLD_H-80: self.pos.y=80

class Game:
    def __init__(self):
        self.save=load_save(); self.state="menu"; self.fullscreen=False
        self.palette=[(231,133,95),(112,171,197),(194,174,103),(151,126,193),
                      (104,183,147),(206,112,139),(190,198,206),(220,159,82)]
        self.traffic=[]
        for i in range(8):
            if i%2==0:
                y=ROAD_Y[(i//2)%len(ROAD_Y)]
                self.traffic.append(Traffic((random.randint(100,WORLD_W-100),y-34),"x",1 if i%4==0 else -1,self.palette[i],random.randint(75,115)))
            else:
                x=ROAD_X[(i//2)%len(ROAD_X)]
                self.traffic.append(Traffic((x+34,random.randint(100,WORLD_H-100)),"y",1 if i%4==1 else -1,self.palette[i],random.randint(70,108)))
        self.player_image=car_surface((54,204,197))
        self.traffic_images=[car_surface(c) for c in self.palette]
        self.toast=""; self.toast_time=0; self.touch_points={}; self.touch_keys=set(); self.reset_run()
        self.state="menu"

    def reset_run(self):
        self.player=pygame.Vector2(250,250); self.angle=0.; self.speed=0.
        self.camera=pygame.Vector2(0,0); self.mission_index=0; self.carrying=False
        self.timer=0.; self.cash=0; self.deliveries=0
        self.coins=[pygame.Vector2(x,y) for x,y in [
            (500,250),(750,500),(1250,250),(1750,750),(2250,500),(2750,1250),
            (2250,1750),(1750,2000),(1250,1750),(750,2250),(250,1250),
            (2750,2250),(1500,250),(2500,750),(1000,1250)]]
    def start(self): self.reset_run(); self.state="play"
    def current_points(self):
        return MISSIONS[self.mission_index] if self.mission_index<len(MISSIONS) else (None,None)
    def target(self):
        p,d=self.current_points()
        return pygame.Vector2(d if self.carrying else p) if p else None
    def notify(self,msg): self.toast=msg; self.toast_time=2.4
    def interact(self):
        if self.state!="play": return
        target=self.target()
        if target and self.player.distance_to(target)<76:
            if not self.carrying:
                self.carrying=True; self.timer=105.; self.notify("Package collected. Make the drop!")
            else:
                self.cash+=100; self.deliveries+=1; self.mission_index+=1
                self.carrying=False; self.timer=0
                if self.mission_index>=len(MISSIONS):
                    self.state="win"
                    self.save["best_cash"]=max(self.save.get("best_cash",0),self.cash)
                    self.save["deliveries"]=self.save.get("deliveries",0)+self.deliveries
                    save_game(self.save)
                else: self.notify("Delivery complete! +$100")
        else: self.notify("Get closer to the marker.")
    def update(self,dt):
        if self.state!="play": return
        k=pygame.key.get_pressed()
        down=lambda key: bool(k[key] or key in self.touch_keys)
        if down(pygame.K_w) or down(pygame.K_UP): self.speed+=300*dt
        if down(pygame.K_s) or down(pygame.K_DOWN): self.speed-=260*dt
        self.speed*=max(0.,1.-1.25*dt); self.speed=clamp(self.speed,-125,315)
        if abs(self.speed)>5:
            turn=(1 if down(pygame.K_d) or down(pygame.K_RIGHT) else 0)-(1 if down(pygame.K_a) or down(pygame.K_LEFT) else 0)
            self.angle+=turn*1.9*dt*(1 if self.speed>=0 else -1)*min(1.,abs(self.speed)/85)
        old=self.player.copy()
        self.player+=pygame.Vector2(math.cos(self.angle),math.sin(self.angle))*self.speed*dt
        self.player.x=clamp(self.player.x,45,WORLD_W-45); self.player.y=clamp(self.player.y,45,WORLD_H-45)
        for b in BUILDINGS:
            if b.inflate(44,44).collidepoint(self.player.x,self.player.y):
                self.player=old; self.speed*=-.18; self.notify("Easy there! That's a building."); break
        for car in self.traffic:
            car.update(dt)
            if self.player.distance_to(car.pos)<39: self.speed*=.88
        if self.carrying:
            self.timer-=dt
            if self.timer<=0:
                self.carrying=False; self.timer=0; self.player=pygame.Vector2(self.current_points()[0])
                self.speed=0; self.notify("Delivery window missed. Package returned.")
        for coin in self.coins[:]:
            if self.player.distance_to(coin)<30:
                self.coins.remove(coin); self.cash+=15; self.notify("+$15 route bonus")
        self.camera.x=clamp(self.player.x-WIDTH/2,0,WORLD_W-WIDTH)
        self.camera.y=clamp(self.player.y-HEIGHT/2,0,WORLD_H-HEIGHT)
        self.toast_time=max(0,self.toast_time-dt)
    def screen_pos(self,p): return int(p[0]-self.camera.x),int(p[1]-self.camera.y)
    def draw_world(self,s):
        s.fill(C["ground"]); cx,cy=int(self.camera.x),int(self.camera.y)
        for x in ROAD_X:
            sx=int(x-cx-ROAD/2)
            pygame.draw.rect(s,C["edge"],(sx-4,-cy,ROAD+8,WORLD_H))
            pygame.draw.rect(s,C["road"],(sx,-cy,ROAD,WORLD_H))
            for y in range(0,WORLD_H,78):
                pygame.draw.line(s,(100,113,121),(sx+ROAD//2,y-cy),(sx+ROAD//2,y+34-cy),3)
        for y in ROAD_Y:
            sy=int(y-cy-ROAD/2)
            pygame.draw.rect(s,C["edge"],(-cx,sy-4,WORLD_W,ROAD+8))
            pygame.draw.rect(s,C["road"],(-cx,sy,WORLD_W,ROAD))
            for x in range(0,WORLD_W,78):
                pygame.draw.line(s,(100,113,121),(x-cx,sy+ROAD//2),(x+34-cx,sy+ROAD//2),3)
        for ix in range(5):
            for iy in range(4):
                px,py=self.screen_pos(((ROAD_X[ix]+ROAD_X[ix+1])/2,(ROAD_Y[iy]+ROAD_Y[iy+1])/2))
                if -220<px<WIDTH+220 and -220<py<HEIGHT+220:
                    pygame.draw.circle(s,(29,66,57),(px,py),25)
                    pygame.draw.circle(s,(54,112,83),(px-5,py-5),12)
        for b in BUILDINGS:
            r=b.move(-int(cx),-int(cy))
            if r.right<-20 or r.left>WIDTH+20 or r.bottom<-20 or r.top>HEIGHT+20: continue
            pygame.draw.rect(s,(8,15,23),r.move(8,10),border_radius=10)
            pygame.draw.rect(s,C["building"],r,border_radius=10)
            pygame.draw.rect(s,C["top"],(r.x+5,r.y+5,r.width-10,15),border_radius=6)
            for wx in range(r.x+16,r.right-12,31):
                for wy in range(r.y+35,r.bottom-12,30):
                    pygame.draw.rect(s,(74,124,143),(wx,wy,12,8),border_radius=2)
        labels=[("OLD HARBOR",250,750),("NEON MARKET",1250,250),("EAST GARDENS",2250,250),
                ("RIVERSIDE",250,1750),("CENTRAL",1250,1250),("SKYLINE",2250,1750)]
        for name,x,y in labels:
            px,py=self.screen_pos((x,y))
            if -100<px<WIDTH+100 and -50<py<HEIGHT+50: draw_text(s,name,SMALL,(125,153,164),(px,py),"center")
    def draw_minimap(self,s):
        box=pygame.Rect(WIDTH-218,20,198,166)
        pygame.draw.rect(s,(9,17,28),box,border_radius=12); pygame.draw.rect(s,(79,112,127),box,2,border_radius=12)
        sx=(box.width-18)/WORLD_W; sy=(box.height-18)/WORLD_H
        for x in ROAD_X:
            px=int(box.x+9+x*sx); pygame.draw.line(s,(90,107,118),(px,box.y+9),(px,box.bottom-9),max(2,int(ROAD*sx)))
        for y in ROAD_Y:
            py=int(box.y+9+y*sy); pygame.draw.line(s,(90,107,118),(box.x+9,py),(box.right-9,py),max(2,int(ROAD*sy)))
        t=self.target()
        if t: pygame.draw.circle(s,C["gold"],(int(box.x+9+t.x*sx),int(box.y+9+t.y*sy)),4)
        pygame.draw.circle(s,C["neon"],(int(box.x+9+self.player.x*sx),int(box.y+9+self.player.y*sy)),5)
        draw_text(s,"CITY MAP",SMALL,C["muted"],(box.centerx,box.bottom+4),"midtop")
    def draw_hud(self,s):
        pygame.draw.rect(s,(8,17,28),(18,18,310,142),border_radius=14)
        pygame.draw.rect(s,(65,105,120),(18,18,310,142),2,border_radius=14)
        draw_text(s,"MIDNIGHT MILE",MED,C["white"],(34,28))
        draw_text(s,"CASH  $"+format(self.cash,"04d"),FONT,C["gold"],(34,70))
        draw_text(s,f"DELIVERIES  {self.deliveries}/{len(MISSIONS)}",SMALL,C["muted"],(34,105))
        draw_text(s,f"SPEED  {int(abs(self.speed)*.62):03d} km/h",SMALL,C["neon"],(34,128))
        target=self.target()
        if target:
            dist=int(self.player.distance_to(target)); name=NAMES[self.mission_index*2+(1 if self.carrying else 0)]
            title="DROP-OFF" if self.carrying else "PICK-UP"
            pygame.draw.rect(s,(8,17,28),(18,HEIGHT-108,380,88),border_radius=13)
            pygame.draw.rect(s,(65,105,120),(18,HEIGHT-108,380,88),2,border_radius=13)
            draw_text(s,title,SMALL,C["gold"],(34,HEIGHT-96))
            draw_text(s,name,MED,C["white"],(34,HEIGHT-75))
            draw_text(s,f"{dist} m away",SMALL,C["muted"],(34,HEIGHT-40))
            if self.carrying:
                bar=pygame.Rect(235,HEIGHT-45,140,10); pygame.draw.rect(s,(52,67,77),bar,border_radius=5)
                pygame.draw.rect(s,C["gold"],(bar.x,bar.y,int(bar.width*clamp(self.timer/105,0,1)),bar.height),border_radius=5)
                draw_text(s,f"{int(self.timer)}s",SMALL,C["white"],(bar.centerx,bar.y-5),"midbottom")
        self.draw_minimap(s)
        if self.toast_time>0:
            box=pygame.Rect(WIDTH//2-220,26,440,42); pygame.draw.rect(s,(8,17,28),box,border_radius=10)
            draw_text(s,self.toast,SMALL,C["white"],box.center,"center")
        if target and self.player.distance_to(target)<64:
            box=pygame.Rect(WIDTH//2-135,HEIGHT-72,270,42); pygame.draw.rect(s,(14,38,48),box,border_radius=10)
            draw_text(s,"[ E ]  INTERACT",FONT,C["neon"],box.center,"center")

    def touch_control(self, finger_id, x, y, pressed=True):
        x=int(x*WIDTH); y=int(y*HEIGHT)
        controls=[
            (pygame.Rect(24,HEIGHT-126,92,92),pygame.K_a),
            (pygame.Rect(126,HEIGHT-126,92,92),pygame.K_d),
            (pygame.Rect(WIDTH-116,HEIGHT-224,92,92),pygame.K_w),
            (pygame.Rect(WIDTH-116,HEIGHT-124,92,92),pygame.K_s),
            (pygame.Rect(WIDTH-252,HEIGHT-112,122,82),pygame.K_e)]
        key=next((k for r,k in controls if r.collidepoint(x,y)),None)
        if pressed and key is not None:
            self.touch_points[finger_id]=key
        else:
            self.touch_points.pop(finger_id,None)
        self.touch_keys=set(self.touch_points.values())
        if pressed and key==pygame.K_e:
            self.interact()
        if pressed and self.state=="menu":
            self.start()
        elif pressed and self.state=="pause":
            self.state="play"
        elif pressed and self.state=="win":
            self.state="menu"

    def draw_touch_controls(self,s):
        controls=[
            (pygame.Rect(24,HEIGHT-126,92,92),"LEFT",pygame.K_a),
            (pygame.Rect(126,HEIGHT-126,92,92),"RIGHT",pygame.K_d),
            (pygame.Rect(WIDTH-116,HEIGHT-224,92,92),"GAS",pygame.K_w),
            (pygame.Rect(WIDTH-116,HEIGHT-124,92,92),"BRAKE",pygame.K_s),
            (pygame.Rect(WIDTH-252,HEIGHT-112,122,82),"ACTION",pygame.K_e)]
        for rect,label,key in controls:
            active=key in self.touch_keys
            fill=(22,104,111,210) if active else (7,18,29,165)
            layer=pygame.Surface((rect.width,rect.height),pygame.SRCALPHA)
            pygame.draw.rect(layer,fill,(0,0,rect.width,rect.height),border_radius=18)
            pygame.draw.rect(layer,(83,207,205,220),layer.get_rect(),2,border_radius=18)
            s.blit(layer,rect.topleft)
            draw_text(s,label,SMALL,C["white"],rect.center,"center")
\n    def overlay(self,s,title,subtitle):
        shade=pygame.Surface((WIDTH,HEIGHT),pygame.SRCALPHA); shade.fill((3,8,15,185)); s.blit(shade,(0,0))
        draw_text(s,title,BIG,C["white"],(WIDTH//2,HEIGHT//2-40),"center")
        draw_text(s,subtitle,FONT,C["neon"],(WIDTH//2,HEIGHT//2+30),"center")
    def draw_menu(self,s):
        s.fill((8,18,30))
        for i in range(8): pygame.draw.line(s,(19,48,61),(0,100+i*82),(WIDTH,100+i*82),1)
        pygame.draw.circle(s,(15,61,76),(WIDTH-160,170),240)
        pygame.draw.circle(s,(19,91,103),(WIDTH-160,170),180,2)
        draw_text(s,"MIDNIGHT",BIG,C["white"],(90,120)); draw_text(s,"MILE",BIG,C["neon"],(90,178))
        draw_text(s,"CITY COURIER",MED,C["gold"],(96,258))
        draw_text(s,"A little city. A long night. Six deliveries.",FONT,C["muted"],(96,320))
        b=pygame.Rect(96,405,230,58); pygame.draw.rect(s,(28,119,126),b,border_radius=12)
        draw_text(s,"START SHIFT  [ENTER]",FONT,C["white"],b.center,"center")
        draw_text(s,"WASD / ARROWS Drive     E Interact     ESC Pause     F11 Fullscreen",SMALL,C["muted"],(96,510))
        draw_text(s,"CAREER DELIVERIES: "+str(self.save.get("deliveries",0))+"     BEST CASH: $"+str(self.save.get("best_cash",0)),SMALL,C["gold"],(96,548))
        draw_text(s,"Explore the city, collect route bonuses and deliver every package before time runs out.",SMALL,C["muted"],(96,600))
    def draw(self,s,now):
        if self.state=="menu": self.draw_menu(s); return
        self.draw_world(s)
        for coin in self.coins:
            x,y=self.screen_pos(coin); pygame.draw.circle(s,(255,194,75),(x,y),8); pygame.draw.circle(s,(255,229,154),(x-2,y-2),3)
        target=self.target()
        if target:
            x,y=self.screen_pos(target); pulse=22+int(5*math.sin(now*4))
            pygame.draw.circle(s,C["gold"],(x,y),pulse,3); pygame.draw.circle(s,C["gold"],(x,y),5)
            draw_text(s,"DROP HERE" if self.carrying else "PICK UP",SMALL,C["white"],(x,y-35),"midbottom")
            pygame.draw.line(s,(70,190,190),self.screen_pos(self.player),(x,y),1)
        for i,car in enumerate(self.traffic):
            p=self.screen_pos(car.pos); img=pygame.transform.rotate(self.traffic_images[i],-car.angle)
            s.blit(img,img.get_rect(center=p))
        p=self.screen_pos(self.player); img=pygame.transform.rotate(self.player_image,-math.degrees(self.angle))
        s.blit(img,img.get_rect(center=p)); self.draw_hud(s); self.draw_touch_controls(s)
        if self.state=="pause": self.overlay(s,"PAUSED","ESC resume   •   R restart   •   Q title")
        elif self.state=="win": self.overlay(s,"CITY CLEARED!","All deliveries complete  •  Final cash: $"+str(self.cash)+"  •  ENTER")

def main():
    global SCREEN,WIDTH,HEIGHT
    game=Game(); running=True
    while running:
        dt=min(CLOCK.tick(FPS)/1000.,.04); now=pygame.time.get_ticks()/1000.
        for e in pygame.event.get():
            if e.type==pygame.QUIT: running=False
            elif e.type==pygame.VIDEORESIZE and not game.fullscreen:
                WIDTH=max(960,e.w); HEIGHT=max(600,e.h); SCREEN=pygame.display.set_mode((WIDTH,HEIGHT),pygame.RESIZABLE)

            elif e.type in (pygame.FINGERDOWN,pygame.FINGERMOTION):
                game.touch_control(e.finger_id,e.x,e.y,True)
            elif e.type==pygame.FINGERUP:
                game.touch_control(e.finger_id,e.x,e.y,False)
            elif e.type==pygame.MOUSEBUTTONDOWN and pygame.mouse.get_focused():
                if pygame.display.get_driver()=="android":
                    mx,my=e.pos
                    game.touch_control(-1,mx/WIDTH,my/HEIGHT,True)
            elif e.type==pygame.MOUSEBUTTONUP:
                game.touch_control(-1,0,0,False)
            elif e.type==pygame.KEYDOWN:
                if e.key==pygame.K_F11:
                    game.fullscreen=not game.fullscreen
                    if game.fullscreen: SCREEN=pygame.display.set_mode((0,0),pygame.FULLSCREEN); WIDTH,HEIGHT=SCREEN.get_size()
                    else: WIDTH,HEIGHT=1280,720; SCREEN=pygame.display.set_mode((WIDTH,HEIGHT),pygame.RESIZABLE)
                elif game.state=="menu" and e.key in (pygame.K_RETURN,pygame.K_SPACE): game.start()
                elif game.state=="play":
                    if e.key==pygame.K_ESCAPE: game.state="pause"
                    elif e.key==pygame.K_e: game.interact()
                elif game.state=="pause":
                    if e.key==pygame.K_ESCAPE: game.state="play"
                    elif e.key==pygame.K_r: game.start()
                    elif e.key==pygame.K_q: game.state="menu"
                elif game.state=="win" and e.key in (pygame.K_RETURN,pygame.K_SPACE): game.state="menu"
        if game.state=="play": game.update(dt)
        game.draw(SCREEN,now); pygame.display.flip()
    pygame.quit(); sys.exit(0)

if __name__=="__main__": main()
