package io.github.jsonderulo.chameleonland;

import java.io.*;
import java.nio.*;
import java.security.*;
import java.util.function.Consumer;
import java.util.zip.GZIPInputStream;

final class RockDisk {
    static final String RK3566="0d5c338d855084b799a542dd94584d4778ef180e3aa2928274a2012735d481eb";
    static void check(boolean condition)throws IOException{
        if(!condition)throw new IOException("Expected the original ROCKNIX RK3566 Generic 20261201 image");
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
    static void extract(InputStream source,File system,Consumer<String> status)throws Exception{
        MessageDigest hash=MessageDigest.getInstance("SHA-256");
        if(!system.createNewFile())throw new IOException("Destination already exists");
        boolean done=false;
        try{
            try(DigestInputStream raw=new DigestInputStream(new BufferedInputStream(source,262144),hash);
                GZIPInputStream disk=new GZIPInputStream(raw,262144);
                OutputStream out=new BufferedOutputStream(new FileOutputStream(system),262144)){
                ByteBuffer gpt=read(disk,1536);
                check(gpt.getLong(512)==0x5452415020494645L&&gpt.getLong(584)==2&&gpt.getInt(596)==128);
                long start=gpt.getLong(1056),end=gpt.getLong(1064);
                check(start==32768&&end==4227071);
                skip(disk,start*512-1536);
                ByteBuffer bpb=read(disk,512);
                int reserved=bpb.getShort(14)&65535,fats=bpb.get(16)&255,table=bpb.getInt(36);
                check(bpb.getShort(11)==512&&bpb.get(13)==8&&bpb.getInt(44)==2&&reserved==32&&fats==2&&table==4088);
                skip(disk,(reserved-1)*512);
                ByteBuffer fat=read(disk,table*512);
                skip(disk,table*512);
                ByteBuffer root=read(disk,4096);
                int cluster=0,size=0;
                for(int i=0;i<4096&&root.get(i)!=0;i+=32){
                    if((root.get(i+11)&0x18)!=0)continue;
                    if(!new String(root.array(),i,11,"US-ASCII").equals("SYSTEM     "))continue;
                    cluster=(root.getShort(i+20)<<16)|(root.getShort(i+26)&65535);
                    size=root.getInt(i+28);break;
                }
                check(cluster>=3&&size==1443495936);
                int last=cluster+(size-1)/4096;
                check((long)last*4+4<=fat.capacity()&&last>cluster);
                // This pinned image stores SYSTEM contiguously. Never treat a fragmented chain as linear.
                for(int i=cluster;i<last;i++)check((fat.getInt(i*4)&0xfffffff)==i+1);
                check((fat.getInt(last*4)&0xfffffff)>=0xffffff8);
                skip(disk,(cluster-3)*4096L);
                byte[] block=new byte[262144];
                int progress=-1;
                for(int offset=0;offset<size;){
                    int count=Math.min(block.length,size-offset);
                    new DataInputStream(disk).readFully(block,0,count);
                    if(offset==0)check(ByteBuffer.wrap(block).getInt()==0x68737173);
                    out.write(block,0,count);offset+=count;
                    int percent=(int)(offset*100L/size);
                    if(progress!=percent){progress=percent;status.accept("Reading ROCKNIX  "+percent+"%");}
                }
                long position=(start+reserved+fats*table)*512+(cluster-2)*4096L+size;
                skip(disk,4294656L*512-position);
                check(disk.read()==-1&&raw.read()==-1);
            }
            byte[] digest=hash.digest();
            for(int i=0;i<digest.length;i++)check((digest[i]&255)==Integer.parseInt(RK3566.substring(i*2,i*2+2),16));
            done=true;
        }finally{if(!done)system.delete();}
    }
}
