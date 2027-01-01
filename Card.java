package io.github.jsonderulo.chameleonland;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.zip.*;
import org.tukaani.xz.XZInputStream;

class Card {
    static final String SHA="933dd6345c6384697a9f7fc2d2f61ae13dc9aa6b1dfdbfc19f99cb26dd4fbe42";
    static final long LENGTH=4474273280L;
    static final int BLOCK=4096;
    final Consumer<String> status;
    RandomAccessFile disk;
    long base;
    int group;
    int descriptorSize=32;
    int files;
    final String digest;
    Card(Consumer<String> status){this(status,SHA);}
    Card(Consumer<String> status,String digest){this.status=status;this.digest=digest;}
    static void require(boolean valid)throws IOException{
        if(!valid)throw new IOException("Select the original Supernova Full R2 .img.xz for the chosen device");
    }
    void install(InputStream source,File parent)throws Exception{
        install(source,parent,null);
    }
    void install(InputStream source,File parent,BitSet needed)throws Exception{
        boolean runtime=needed!=null;
        File img=new File(parent,"card.tmp"),dest=new File(parent,"root"),stage=new File(parent,"install");
        if(dest.exists())throw new IOException("System already installed");
        if(stage.exists())throw new IOException("Incomplete install. Remove staging files and retry.");
        if(runtime&&parent.getUsableSpace()<1400000000L)throw new IOException("Allow 1.4 GB to prepare Linux tools");
        if(!runtime&&parent.getUsableSpace()<8200000000L)throw new IOException("Allow 8.2 GB of free internal storage during install.");
        try{
            MessageDigest md=MessageDigest.getInstance("SHA-256");
            try(InputStream digest=new DigestInputStream(new BufferedInputStream(source,262144),md);
                DataInputStream xz=new DataInputStream(new XZInputStream(digest,75000));RandomAccessFile out=new RandomAccessFile(img,"rw")){
                long total=0;byte[] buf=new byte[runtime?ToolsDisk.CHUNK:524288];
                out.setLength(0);
                while(total<LENGTH){
                    int n=(int)Math.min(LENGTH-total,buf.length);
                    xz.readFully(buf,0,n);
                    if(!runtime||needed.get((int)(total/ToolsDisk.CHUNK))){
                        if(runtime)out.seek(total);
                        out.write(buf,0,n);
                    }
                    total+=n;
                    if(total%(32<<20)==0)status.accept("Unpacking SD image   "+total*100/LENGTH+"%");
                }
                require(xz.read()==-1);
            }
            StringBuilder hex=new StringBuilder();
            for(byte b:md.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));
            require(hex.toString().equals(digest));
            extractRoot(img,stage);
            if(runtime){
                for(String dir:"dev proc tmp root etc".split(" "))new File(stage,dir).mkdirs();
                Files.move(stage.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE);
                return;
            }
            status.accept("Setting up the storage partition");
            File mmc=new File(stage,"mnt/mmc");
            unpack(stage,"muos.init.zip",mmc,"init/");
            unpack(stage,"muos.portmaster.zip",mmc,"mnt/mmc/");
            unpack(stage,"muos.portmaster.zip",new File(stage,"roms"),"roms/");
            File shared=new File(stage,"opt/muos/share"),store=new File(mmc,"MUOS");
            for(File child:Objects.requireNonNull(shared.listFiles())){
                File location=new File(store,child.getName());
                if(!location.exists()&&child.isDirectory())link(location,child);
            }
            File run=new File(stage,"run/muos");run.mkdirs();
            link(new File(run,"storage"),store);
            new File(mmc,"ROMS").mkdirs();
            new File(stage,"opt/muos/log").mkdirs();
            Files.write(new File(stage,"opt/muos/config/settings/advanced/audio_ready").toPath(),new byte[]{48});
            Files.move(stage.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE);
        }finally{
            img.delete();
            if(stage.exists())cleanup(stage);
        }
    }
    static void cleanup(File file)throws IOException{
        if(Files.isDirectory(file.toPath(),LinkOption.NOFOLLOW_LINKS)){
            // Guest programs can leave private directories without owner access.
            if(!file.canRead())file.setReadable(true,true);
            if(!file.canExecute())file.setExecutable(true,true);
            if(!file.canWrite())file.setWritable(true,true);
            File[] children=file.listFiles();
            if(children==null)throw new IOException("Cannot read directory for removal: "+file.getName());
            for(File f:children)cleanup(f);
        }
        Files.deleteIfExists(file.toPath());
    }
    static void link(File path,File target)throws IOException{
        Files.createSymbolicLink(path.toPath(),path.getParentFile().toPath().relativize(target.toPath()));
    }
    void unpack(File root,String name,File to,String prefix)throws IOException{
        try(ZipInputStream z=new ZipInputStream(new BufferedInputStream(new FileInputStream(new File(root,"opt/muos/share/archive/"+name))))){
            ZipEntry e;byte[] buf=new byte[65536];
            while((e=z.getNextEntry())!=null){
                if(!e.getName().startsWith(prefix)||e.getName().equals(prefix))continue;
                File target=new File(to,e.getName().substring(prefix.length()));
                require(target.getCanonicalPath().startsWith(to.getCanonicalPath()+"/"));
                if(e.isDirectory()){target.mkdirs();continue;}
                target.getParentFile().mkdirs();
                try(OutputStream o=new FileOutputStream(target)){
                    int n;while((n=z.read(buf))!=-1)o.write(buf,0,n);
                }
                target.setExecutable(true,true);
            }
        }
    }
    ByteBuffer at(long pos,int size)throws IOException{
        byte[] bytes=new byte[size];disk.seek(pos);disk.readFully(bytes);
        return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
    }
    void extents(ByteBuffer e,int[] blocks)throws IOException{
        require(e.getShort(0)==(short)0xf30a);
        for(int i=0;i<e.getShort(2);i++){
            int off=12+i*12,first=e.getInt(off);
            if(e.getShort(6)>0)extents(at(base+(long)e.getInt(off+4)*BLOCK,BLOCK),blocks);
            else{
                int length=Short.toUnsignedInt(e.getShort(off+4));
                if(length>32768)continue;
                for(int j=0;j<length&&first+j<blocks.length;j++)blocks[first+j]=e.getInt(off+8)+j;
            }
        }
    }
    void extractRoot(File img,File stage)throws IOException{
        try(RandomAccessFile f=new RandomAccessFile(img,"r")){
            disk=f;
            ByteBuffer header=at(512,128);
            require(header.getLong(0)==0x5452415020494645L);
            base=512*at(header.getLong(72)*512+4L*header.getInt(84),64).getLong(32);
            ByteBuffer sb=at(base+1024,256);
            require(sb.getShort(56)==(short)0xef53&&sb.getInt(24)==2&&sb.getShort(88)==256);
            group=sb.getInt(40);
            node(2,stage);
        }
    }
    boolean include(File path){return true;}
    boolean index(int[] blocks){return false;}
    void node(int number,File path)throws IOException{
        if(!include(path))return;
        int idx=number-1;
        int table=at(base+BLOCK+(long)descriptorSize*(idx/group),32).getInt(8);
        ByteBuffer inode=at(base+BLOCK*(long)table+256L*(idx%group),256);
        int type=inode.getShort(0)&0xf000,size=inode.getInt(4);
        if(type!=0x4000&&type!=0x8000&&type!=0xa000)return;
        if(++files%500==0)status.accept("Installing ROOTFS   "+files+" entries");
        boolean tiny=type==0xa000&&size<60;
        int[] blocks=new int[(size+BLOCK-1)/BLOCK];
        if(!tiny&&size>0)extents(inode.position(40).slice().order(ByteOrder.LITTLE_ENDIAN),blocks);
        boolean tracing=index(blocks);
        if(tracing&&type!=0x4000)return;
        if(type==0xa000){
            byte[] bytes=tiny?Arrays.copyOfRange(inode.array(),40,40+size):at(base+(long)blocks[0]*BLOCK,size).array();
            Files.createSymbolicLink(path.toPath(),Paths.get(new String(bytes,"UTF-8")));return;
        }
        if(type==0x4000){
            if(!tracing)require(path.mkdir());
            for(int b:blocks){
                if(b==0)continue;
                ByteBuffer dir=at(base+(long)b*BLOCK,BLOCK);
                for(int p=0;p<BLOCK;){
                    int id=dir.getInt(p),len=Short.toUnsignedInt(dir.getShort(p+4));
                    require(len>=8);
                    if(id!=0){
                        String name=new String(dir.array(),p+8,dir.get(p+6)&255,"UTF-8");
                        require(!name.contains("/")&&!name.isEmpty());
                        if(!name.equals(".")&&!name.equals(".."))node(id,new File(path,name));
                    }
                    p+=len;
                }
            }
        }else{
            try(OutputStream out=new BufferedOutputStream(new FileOutputStream(path),65536)){
                byte[] buf=new byte[BLOCK];
                for(int b:blocks){
                    if(b==0)Arrays.fill(buf,(byte)0);
                    else{disk.seek(base+(long)b*BLOCK);disk.readFully(buf);}
                    out.write(buf,0,Math.min(size,BLOCK));size-=BLOCK;
                }
            }
            if((inode.getShort(0)&0111)!=0)path.setExecutable(true,true);
        }
    }
}
