package io.github.jsonderulo.chameleonland;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.function.Consumer;
import org.tukaani.xz.XZInputStream;

final class ArkDisk extends Card {
    static final String ARK="616c561f34c39cfb36b9b414109a78a25b12e97bb533517d07b5aecb84ce3233";
    static final int CHUNK=32768;
    static final long START=237568L*512,SIZE=1900544L*BLOCK,TOTAL=7988051968L;
    final BitSet trace;
    File root;
    ArkDisk(Consumer<String> status,BitSet trace){
        super(status,ARK);
        this.trace=trace;
        descriptorSize=64;
    }
    @Override ByteBuffer at(long pos,int size)throws IOException{
        if(trace!=null)trace.set((int)(pos/CHUNK),(int)((pos+size-1)/CHUNK)+1);
        return super.at(pos,size);
    }
    @Override boolean index(int[] blocks){
        if(trace==null)return false;
        for(int b:blocks)if(b>0)trace.set(b/(CHUNK/BLOCK));
        return true;
    }
    static final String[] TREES={"bin","lib","etc/emulationstation","etc/fonts","etc/localtime","etc/alternatives/awk","usr/bin/emulationstation",
        "usr/share/fonts","usr/share/fontconfig","usr/share/zoneinfo","usr/lib/aarch64-linux-gnu/pulseaudio",
        "usr/lib/aarch64-linux-gnu/gconv","opt/retroarch/bin/retroarch","home/ark/.config/retroarch/retroarch.cfg",
        "home/ark/.emulationstation/es_settings.cfg","tempthemes/es-theme-sagabox"};
    @Override boolean include(File path){
        if(path.equals(root))return true;
        String name=path.getPath().substring(root.getPath().length()+1).replace(File.separatorChar,'/');
        for(String tree:TREES)if(name.equals(tree)||name.startsWith(tree+"/")||tree.startsWith(name+"/"))return true;
        if(name.equals("home/ark/.config/retroarch/cores"))return true;
        if(name.startsWith("home/ark/.config/retroarch/cores/"))return path.getName().matches("(gambatte|mgba|fceumm|snes9x|genesis_plus_gx|swanstation)_libretro[.](so|info)");
        if(name.startsWith("usr/bin/"))return path.getName().matches("bash|sh|dash|cat|mkdir|ln|ls|chmod|grep|cp|rm|awk|mawk|sed|dirname|basename|touch|env|find|tr|cut|head|tail|sort|sync");
        if(name.startsWith("usr/lib/aarch64-linux-gnu/")||name.startsWith("usr/lib/")||name.startsWith("usr/local/lib/"))
            return path.getName().contains(".so")&&!path.getName().matches("lib(Qt.*|LLVM.*|webkit.*|[Mm]ali.*|clang.*|flite.*)");
        return name.equals("usr/local")||name.equals("usr/local/lib");
    }
    void extract(File image,File dest)throws IOException{
        root=dest;
        try(RandomAccessFile input=new RandomAccessFile(image,"r")){
            disk=input;
            ByteBuffer sb=at(1024,1024);
            if(sb.getInt(4)!=SIZE/BLOCK||sb.getShort(56)!=(short)0xef53||sb.getInt(24)!=2||
               sb.getShort(88)!=256||sb.getShort(254)!=descriptorSize)throw new IOException("Unexpected ArkOS Linux partition");
            group=sb.getInt(40);
            node(2,root);
        }
    }
    void install(InputStream source,File slot,BitSet needed)throws Exception{
        File image=new File(slot,"ark.tmp");
        MessageDigest hash=MessageDigest.getInstance("SHA-256");
        try{
            try(InputStream digest=new DigestInputStream(new BufferedInputStream(source,262144),hash);
                DataInputStream xz=new DataInputStream(new XZInputStream(digest,75000));
                RandomAccessFile out=new RandomAccessFile(image,"rw")){
                byte[] buf=new byte[CHUNK];
                xz.readFully(buf);
                ByteBuffer header=ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN);
                if(header.getLong(512)!=0x5452415020494645L||header.getLong(584)!=2||header.getInt(596)!=128||
                   header.getLong(1440)!=START/512||header.getLong(1448)!=15445614)throw new IOException("Choose the ArkOS RGB30 02092025 image");
                RockDisk.skip(xz,START-CHUNK);
                out.setLength(SIZE);
                int percent=-1;
                for(int i=0;i<SIZE/CHUNK;i++){
                    xz.readFully(buf);
                    if(needed.get(i)){
                        if(i==0||!needed.get(i-1))out.seek((long)i*CHUNK);
                        out.write(buf);
                    }
                    int progress=(int)(i*100L*CHUNK/SIZE);
                    if(progress!=percent){percent=progress;status.accept("Reading ArkOS  "+percent+"%");}
                }
                RockDisk.skip(xz,TOTAL-START-SIZE);
                if(xz.read()!=-1)throw new IOException("Unexpected ArkOS size");
            }
            byte[] sum=hash.digest();
            for(int i=0;i<sum.length;i++)if((sum[i]&255)!=Integer.parseInt(ARK.substring(i*2,i*2+2),16))
                throw new IOException("ArkOS checksum mismatch");
            extract(image,new File(slot,"root"));
        }finally{Files.deleteIfExists(image.toPath());}
    }
}
