"""Assemble Spark Garden, an original 32 KiB Game Boy homebrew demo."""
from pathlib import Path
rom=bytearray(32768)
labels={}
jumps=[]
pc=0x150

def put(*data):
    global pc
    rom[pc:pc+len(data)]=bytes(data)
    pc+=len(data)

def label(name):
    labels[name]=pc

def jump(op,name):
    jumps.append((pc+1,name))
    put(op,0)

def tile(rows):
    for row in rows:
        for plane in range(2):
            put(sum(((int(v)>>plane)&1)<<(7-i) for i,v in enumerate(row)))

rom[0x100:0x104]=bytes([0,0xc3,0x50,1])
rom[0x134:0x140]=b'SPARK GARDEN'
rom[0x14d]=(-sum(rom[0x134:0x14d])-25)&255
put(0xf3,0x31,0xfe,0xff)
label('wait')
put(0xf0,0x44,0xfe,144)
jump(0x38,'wait')
put(0xaf,0xe0,0x40,0xe0,0x42,0xe0,0x43)
put(0x21,0,0xfe,0x06,160)
label('wipe')
put(0x22,0x05)
jump(0x20,'wipe')
put(0x11,0,4,0x21,0,0x80,0x06,64)
label('copy')
put(0x1a,0x13,0x22,0x05)
jump(0x20,'copy')
put(0x21,0,0x98,0x06,4,0x0e,0,0xaf)
label('fill')
put(0x22,0x0d)
jump(0x20,'fill')
put(0x05)
jump(0x20,'fill')
put(0x21,0,0xfe)
for x in [80,80,1,0,48,48,2,0]:
    put(0x36,x,0x23)
put(0x3e,0xe4,0xe0,0x47,0xe0,0x48,0x3e,0x93,0xe0,0x40,0x1e,0)
label('frame')
put(0xf0,0x44,0xfe,144)
jump(0x30,'frame')
label('blank')
put(0xf0,0x44,0xfe,144)
jump(0x38,'blank')
put(0x3e,0x20,0xe0,0,0xf0,0,0xf0,0,0xf0,0,0x2f,0x4f)
for i,(addr,limit,op) in enumerate([(1,160,0x34),(1,8,0x35),(0,16,0x35),(0,144,0x34)]):
    put(0xcb,0x41+8*i,0x28,9,0x21,addr,0xfe,0x7e,0xfe,limit,0x28,1,op)
for addr in [0,1]:
    put(0xfa,addr,0xfe,0x47,0xfa,addr+4,0xfe,0x90,0xc6,6,0xfe,13)
    jump(0x30,'frame')
put(0x1c,0x7b,0xe6,15,0x6f,0x26,0x98,0x36,3)
for addr,rot,base in [(4,1,24),(5,3,16)]:
    put(0xf0,4,0x83,*([7]*rot),0xe6,0x70,0xc6,base,0xea,addr,0xfe)
put(0xc3,labels['frame']&255,labels['frame']>>8)
for pos,name in jumps:
    delta=labels[name]-pos-1
    assert -128<=delta<128
    rom[pos]=delta&255
assert pc<1024
pc=1024
tile(['33333333','33333333','33333333','33323333','33333333','33333333','33333333','33333333'])
tile(['00200200','02122120','21111112','21011012','21111112','02111120','00222200','02000020'])
tile(['00011000','00011000','00122100','11211211','11211211','00122100','00011000','00011000'])
tile(['33333333','33311333','33100133','31000013','31000013','33100133','33311333','33333333'])
rom[0x14e:0x150]=(sum(rom)&65535).to_bytes(2,'big')
Path('out').mkdir(exist_ok=True)
Path('out/Spark Garden.gb').write_bytes(rom)
