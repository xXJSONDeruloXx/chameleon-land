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
    static void extract(InputStream source,File system,Consumer<String> status)throws Exception{
        extract(source,system,status,false);
    }
    static void extract(InputStream source,File system,Consumer<String> status,boolean knulli)throws Exception{
        String expected=knulli?KNULLI:RK3566;
        String title=knulli?"KNULLI":"ROCKNIX";
        MessageDigest hash=MessageDigest.getInstance("SHA-256");
        if(!system.createNewFile())throw new IOException("Destination already exists");
        boolean done=false;
        try{
            try(DigestInputStream raw=new DigestInputStream(new BufferedInputStream(source,262144),hash);
                GZIPInputStream disk=new GZIPInputStream(raw,262144);
                OutputStream out=new BufferedOutputStream(new FileOutputStream(system),262144)){
                int entry=(knulli?160*512+2*128:1024);
                ByteBuffer gpt=read(disk,entry+128);
                check(gpt.getLong(512)==0x5452415020494645L&&gpt.getLong(584)==(knulli?160:2)&&gpt.getInt(596)==128);
                long start=gpt.getLong(entry+32),end=gpt.getLong(entry+40);
                check(knulli?start==147456&&end==10633215:start==32768&&end==4227071);
                skip(disk,start*512-gpt.capacity());
                ByteBuffer bpb=read(disk,512);
                int reserved=bpb.getShort(14)&65535,fats=bpb.get(16)&255,table=bpb.getInt(36);
                check(bpb.getShort(11)==512&&bpb.get(13)==8&&bpb.getInt(44)==2&&reserved==32&&fats==2&&table==(knulli?10224:4088));
                skip(disk,(reserved-1)*512);
                ByteBuffer fat=read(disk,table*512);
                skip(disk,table*512);
                ByteBuffer root=read(disk,4096);
                int directory=2;
                if(knulli){
                    directory=find(root,"BOOT       ",true,0);
                    check(directory==19964);
                    skip(disk,(directory-3)*4096L);
                    root=read(disk,4096);
                }
                int size=knulli?2111131648:1443495936;
                int cluster=find(root,knulli?"BATOCERA   ":"SYSTEM     ",false,size);
                check(cluster>directory&&cluster<fat.capacity()/4);
                int last=cluster+(size-1)/4096;
                check((long)last*4+4<=fat.capacity()&&last>cluster);
                // This pinned image stores SYSTEM contiguously. Never treat a fragmented chain as linear.
                for(int i=cluster;i<last;i++)check((fat.getInt(i*4)&0xfffffff)==i+1);
                check((fat.getInt(last*4)&0xfffffff)>=0xffffff8);
                skip(disk,(cluster-directory-1)*4096L);
                byte[] block=new byte[262144];
                int progress=-1;
                for(int offset=0;offset<size;){
                    int count=Math.min(block.length,size-offset);
                    new DataInputStream(disk).readFully(block,0,count);
                    if(offset==0)check(ByteBuffer.wrap(block).getInt()==0x68737173);
                    out.write(block,0,count);offset+=count;
                    int percent=(int)(offset*100L/size);
                    if(progress!=percent){progress=percent;status.accept("Reading "+title+"  "+percent+"%");}
                }
                long position=(start+reserved+fats*table)*512+(cluster-2)*4096L+size;
                skip(disk,(knulli?11681832L:4294656L)*512-position);
                check(disk.read()==-1&&raw.read()==-1);
            }
            byte[] digest=hash.digest();
            for(int i=0;i<digest.length;i++)check((digest[i]&255)==Integer.parseInt(expected.substring(i*2,i*2+2),16));
            done=true;
        }finally{if(!done)system.delete();}
    }
}
