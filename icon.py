from PIL import Image, ImageDraw
for name,s in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
    im=Image.new('RGBA',(768,768),(0,0,0,0)); d=ImageDraw.Draw(im); y=(255,193,7,255)
    d.rounded_rectangle((24,24,744,744),170,fill=(18,18,22,255))
    d.rounded_rectangle((304,130,464,430),80,fill=y)               # microfone
    d.arc((234,210,534,500),0,180,fill=y,width=34)
    d.rectangle((367,495,401,560),fill=y)
    for i,w in enumerate((420,300)):                                # linhas de texto
        d.rounded_rectangle((384-w//2,590+i*65,384+w//2,624+i*65),17,fill=(255,255,255,255))
    import os; os.makedirs(f'res/mipmap-{name}',exist_ok=True)
    im.resize((s,s),Image.LANCZOS).save(f'res/mipmap-{name}/ic_launcher.png')
