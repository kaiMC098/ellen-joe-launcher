from PIL import Image, ImageDraw
import random, os
OUT="/data/user/0/ai.antigem/files/home/projects/ellen-joe-launcher/app/src/main/res/drawable-nodpi"
os.makedirs(OUT, exist_ok=True)
W,H=1280,720

def vgrad(top,bottom):
    small=Image.new("RGB",(1,H))
    for y in range(H):
        t=y/(H-1)
        small.putpixel((0,y),tuple(int(top[i]+(bottom[i]-top[i])*t) for i in range(3)))
    return small.resize((W,H))

def blocks(d, y0, colors, block=32, seed=1):
    random.seed(seed)
    y=y0
    while y < H:
        x=0
        while x < W:
            c=random.choice(colors)
            d.rectangle([x,y,x+block-1,y+block-1],fill=c,outline=(0,0,0))
            x+=block
        y+=block

def stars(d, n, seed, ymax=400):
    random.seed(seed)
    for _ in range(n):
        x=random.randint(0,W-1); y=random.randint(0,ymax); s=random.choice([2,2,3,4])
        d.rectangle([x,y,x+s,y+s],fill=(255,235,242))

def glow_line(img, pts, color, width=5):
    overlay=Image.new("RGBA",(W,H),(0,0,0,0)); od=ImageDraw.Draw(overlay)
    od.line(pts,fill=color+(110,),width=width*3,joint="curve")
    od.line(pts,fill=color+(255,),width=width,joint="curve")
    return Image.alpha_composite(img.convert("RGBA"),overlay).convert("RGB")

# 1 Ellen: dark burgundy night, pink moon, cracked neon, blocky silhouette hills
img=vgrad((43,17,28),(23,16,20)); d=ImageDraw.Draw(img,"RGBA")
d.ellipse([940,50,1140,250],fill=(255,183,200))
d.ellipse([905,35,1105,235],fill=(43,17,28))
stars(d,120,7,430)
blocks(d,H-160,[(46,22,34),(58,26,40),(38,18,28)],32,3)
blocks(d,H-96,[(84,38,44),(66,28,36)],32,4)
img=glow_line(img,[(80,120),(300,190),(220,320),(420,390),(340,540)],(255,92,138),5)
img=glow_line(img,[(1060,300),(940,410),(1010,520)],(255,122,162),3)
img.save(f"{OUT}/wp_ellen.jpg",quality=85)

# 2 Grass day: blue sky, square sun, blocky clouds, green/brown terrain
img=vgrad((94,180,232),(190,232,255)); d=ImageDraw.Draw(img,"RGBA")
d.rectangle([1030,60,1130,160],fill=(255,220,90),outline=(225,180,60))
for cx,cy,w in [(180,110,240),(620,80,300),(420,180,180)]:
    for i in range(4):
        d.rectangle([cx+i*70,cy+((i%2)*18),cx+i*70+w//3,cy+44+((i%2)*14)],fill=(255,255,255))
blocks(d,H-230,[(95,190,74),(76,168,58),(112,205,88)],32,11)
blocks(d,H-118,[(138,90,51),(120,74,42),(155,104,60)],32,12)
img.save(f"{OUT}/wp_grass.jpg",quality=85)

# 3 Diamond cave
img=vgrad((10,38,52),(8,25,34)); d=ImageDraw.Draw(img,"RGBA")
stars(d,60,21,500)
# stalactites
for x in range(40,W,140):
    d.polygon([(x,0),(x+70,0),(x+35,190)],fill=(24,62,78),outline=(10,30,40))
blocks(d,H-150,[(18,52,66),(24,66,80),(14,42,56)],32,22)
random.seed(23)
for _ in range(26):
    x=random.randint(60,W-80); y=random.randint(H-320,H-90); s=random.randint(10,26)
    d.polygon([(x,y-s),(x+s,y),(x,y+s),(x-s,y)],fill=(120,225,245),outline=(220,250,255))
img=glow_line(img,[(120,650),(520,520),(900,610)],(90,210,235),3)
img.save(f"{OUT}/wp_diamond.jpg",quality=85)

# 4 Ender purple
img=vgrad((28,12,52),(16,8,32)); d=ImageDraw.Draw(img,"RGBA")
d.ellipse([120,60,300,240],fill=(220,200,255)); d.ellipse([155,90,265,200],fill=(190,160,240))
stars(d,180,31,520)
for x,hgt in [(180,330),(520,410),(900,300),(1120,360)]:
    d.rectangle([x,H-140-hgt,x+90,H-130],fill=(24,14,40),outline=(80,50,140))
    d.rectangle([x-6,H-165-hgt,x+96,H-132-hgt],fill=(36,20,58))
    d.polygon([(x+45,H-190-hgt),(x+25,H-165-hgt),(x+65,H-165-hgt)],fill=(210,120,255))
blocks(d,H-140,[(26,16,44),(34,20,54)],32,32)
img=glow_line(img,[(250,618),(640,560),(1080,625)],(190,120,255),4)
img.save(f"{OUT}/wp_ender.jpg",quality=85)
print("saved", os.listdir(OUT))
