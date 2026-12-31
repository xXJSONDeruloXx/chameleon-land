package io.github.jsonderulo.chameleonland;

import java.io.*;
import java.nio.*;
import java.security.*;
import java.util.function.Consumer;
import java.util.zip.GZIPInputStream;

final class RockDisk {
    static final String RK3566="0d5c338d855084b799a542dd94584d4778ef180e3aa2928274a2012735d481eb";
    static void check(boolean condition)throws IOException{
        if(!condition)throw new IOException("Image layout or checksum mismatch. Choose the original compressed SD image for this target.");
    }
    static ByteBuffer read(InputStream in,int count)throws IOException{
        byte[] bytes=new byte[count];
        new DataInputStream(in).readFully(bytes);
        return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
    }
    static void skip(InputStream in,long bytes)throws IOException{
        check(bytes>=0);
        while(bytes>0){
            long n=in.skip(bytes);
            if(n<=0)throw new EOFException("Truncated SD image");
            bytes-=n;
        }
    }
    static final String KNULLI="d253ddaef8eab181e0f061a12f291bcce28a23941a3ab1fc68d1de8cba268fe8";
    static final String BATOCERA="8b1bf4b4f90effc6056dddb558b3ae2642ce13b0531b7a8e3303c64c48cba9c9";
    enum Layout {
        ROCK("ROCKNIX",RK3566,32768,4227071,4088,2,1443495936,4294656),
        GLADIATOR("KNULLI",KNULLI,147456,10633215,10224,19964,2111131648,11681832),
        BAT44("Batocera",BATOCERA,2048,16779263,16360,2061,1788424192,17827840);
        final String title,digest;
        final int start,end,fat,folder,size,sectors;
        Layout(String title,String digest,int start,int end,int fat,int folder,int size,int sectors){
            this.title=title;this.digest=digest;this.start=start;this.end=end;
            this.fat=fat;this.folder=folder;this.size=size;this.sectors=sectors;
        }
    }
    static int find(ByteBuffer directory,String name,boolean folder,int size)throws IOException{
        for(int i=0;i<4096&&directory.get(i)!=0;i+=32){
            int attr=directory.get(i+11)&255;
            if((attr&8)!=0||((attr&16)!=0)!=folder)continue;
            if(!new String(directory.array(),i,11,"US-ASCII").equals(name))continue;
            check(directory.getInt(i+28)==size);
            return (directory.getShort(i+20)<<16)|(directory.getShort(i+26)&65535);
        }
        throw new IOException("Missing image entry "+name.trim());
    }
    static File cores(File system){return new File(system.getPath()+".cores");}
    static void copy(InputStream disk,OutputStream out,ByteBuffer fat,int cluster,int size,String title,Consumer<String> status)throws IOException{
        int last=cluster+(size-1)/4096;
        check(cluster>=2&&(long)last*4+4<=fat.capacity()&&last>cluster);
        for(int i=cluster;i<last;i++)check((fat.getInt(i*4)&0xfffffff)==i+1);
        check((fat.getInt(last*4)&0xfffffff)>=0xffffff8);
        byte[] block=new byte[262144];
        DataInputStream data=new DataInputStream(disk);
        int progress=-1;
        for(int offset=0;offset<size;){
            int count=Math.min(block.length,size-offset);
            data.readFully(block,0,count);
            if(offset==0)check(ByteBuffer.wrap(block).getInt()==0x68737173);
            out.write(block,0,count);offset+=count;
            int percent=(int)(offset*100L/size);
            if(progress!=percent){progress=percent;status.accept("Reading "+title+"  "+percent+"%");}
        }
    }
    static void extract(InputStream source,File system,Consumer<String> status,Layout layout)throws Exception{
        String expected=layout.digest,title=layout.title;
        MessageDigest hash=MessageDigest.getInstance("SHA-256");
        if(!system.createNewFile())throw new IOException("Destination already exists");
        boolean done=false,createdCores=false;
        try{
            try(DigestInputStream raw=new DigestInputStream(new BufferedInputStream(source,262144),hash);
                GZIPInputStream disk=new GZIPInputStream(raw,262144);
                OutputStream out=new BufferedOutputStream(new FileOutputStream(system),262144)){
                long start=layout.start;
                if(layout==Layout.BAT44){
                    ByteBuffer mbr=read(disk,512);
                    check((mbr.getShort(510)&65535)==0xaa55&&mbr.get(450)==12&&mbr.getInt(454)==start&&
                        mbr.getInt(458)==layout.end-start+1&&mbr.getInt(470)==layout.end+1);
                    skip(disk,start*512-512);
                }else{
                    boolean knulli=layout==Layout.GLADIATOR;
                    int entry=knulli?160*512+2*128:1024;
                    ByteBuffer gpt=read(disk,entry+128);
                    check(gpt.getLong(512)==0x5452415020494645L&&gpt.getLong(584)==(knulli?160:2)&&gpt.getInt(596)==128);
                    check(gpt.getLong(entry+32)==start&&gpt.getLong(entry+40)==layout.end);
                    skip(disk,start*512-gpt.capacity());
                }
                ByteBuffer bpb=read(disk,512);
                int reserved=bpb.getShort(14)&65535,fats=bpb.get(16)&255,table=bpb.getInt(36);
                check(bpb.getShort(11)==512&&bpb.get(13)==8&&bpb.getInt(44)==2&&reserved==32&&fats==2&&table==layout.fat);
                skip(disk,(reserved-1)*512);
                ByteBuffer fat=read(disk,table*512);
                skip(disk,table*512);
                ByteBuffer root=read(disk,4096);
                int directory=2;
                if(layout.folder!=2){
                    directory=find(root,"BOOT       ",true,0);
                    check(directory==layout.folder);
                    skip(disk,(directory-3)*4096L);
                    root=read(disk,4096);
                }
                int size=layout.size;
                int cluster=find(root,layout==Layout.ROCK?"SYSTEM     ":"BATOCERA   ",false,size);
                check(cluster>directory&&cluster<fat.capacity()/4);
                skip(disk,(cluster-directory-1)*4096L);
                copy(disk,out,fat,cluster,size,title,status);
                long position=(start+reserved+fats*table)*512+(cluster-2)*4096L+size;
                if(layout==Layout.BAT44){
                    int bytes=547258368;
                    int extra=find(root,"RUFOMA~1   ",false,bytes);
                    check(extra==445557);
                    long gap=(extra-cluster)*4096L-size;
                    skip(disk,gap);
                    if(!cores(system).createNewFile())throw new IOException("Core output already exists");
                    createdCores=true;
                    try(OutputStream dest=new BufferedOutputStream(new FileOutputStream(cores(system)),262144)){
                        copy(disk,dest,fat,extra,bytes,"Batocera cores",status);
                    }
                    position+=gap+bytes;
                }
                status.accept("Verifying "+title+" image");
                skip(disk,layout.sectors*512L-position);
                check(disk.read()==-1&&raw.read()==-1);
            }
            byte[] digest=hash.digest();
            for(int i=0;i<digest.length;i++)check((digest[i]&255)==Integer.parseInt(expected.substring(i*2,i*2+2),16));
            done=true;
        }finally{if(!done){system.delete();if(createdCores)cores(system).delete();}}
    }
}
