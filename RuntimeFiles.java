package io.github.jsonderulo.chameleonland;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;

final class RuntimeFiles {
    static final String TOOLS="https://github.com/MustardOS/release/releases/download/2612_SUPERNOVA_FULL_R2/MustardOS_Anbernic-RG35XX-H_2612_979c89724.img.xz";
    static final String LIBS="https://github.com/ROCKNIX/distribution/releases/download/20261202/ROCKNIX-RK3566.aarch64-20261201-Generic.img.gz";
    interface Source { InputStream open(String address)throws IOException; }
    final Shelf shelf;
    final File cache;
    RuntimeFiles(Shelf shelf){
        this.shelf=shelf;
        cache=new File(shelf.context.getFilesDir(),"linux-runtime");
    }
    File find(boolean libraries,boolean arm32){
        File root=new File(cache,libraries?"rk-20261201":"tools-2612-r2");
        if(ready(root,libraries,arm32))return root;
        for(String id:shelf.list(false)){
            String model=shelf.model(id);
            if(libraries?!(Overlay.ROCK.equals(model)||(arm32&&Overlay.needs32(model))):Overlay.supported(model))continue;
            root=new File(shelf.dir(id),"root");
            if(ready(root,libraries,arm32))return root;
        }
        return null;
    }
    static boolean ready(File root,boolean libraries,boolean arm32){
        if(!libraries)return Shelf.regular(new File(root,"usr/bin/unsquashfs"))&&new File(root,"usr/lib/libvulkan.so.1").isFile();
        return arm32?Shelf.regular(new File(root,"usr/lib32/ld-linux-armhf.so.3")):
            Shelf.regular(new File(root,"usr/lib/ld-linux-aarch64.so.1"))&&Shelf.folder(new File(root,"usr/lib/dri"));
    }
    String missing(String model){
        if(!Overlay.supported(model))return "";
        boolean tools=find(false,false)==null;
        boolean libraries=(Overlay.needs32(model)||Overlay.needsMesa(model))&&find(true,Overlay.needs32(model))==null;
        if(!tools&&!libraries)return "";
        return (tools?"Supernova Linux tools (883 MB)":"")+(tools&&libraries?" and ":"")+
            (libraries?"ROCKNIX libraries (1.46 GB)":"");
    }
    File prepare(String model,Source source,Consumer<String> status)throws Exception{
        if(!Overlay.supported(model))return null;
        File tools=find(false,false);
        if(tools==null)tools=fetch(false,null,source,status);
        if((Overlay.needs32(model)||Overlay.needsMesa(model))&&find(true,Overlay.needs32(model))==null)
            fetch(true,tools,source,status);
        return tools;
    }
    File fetch(boolean libraries,File tools,Source source,Consumer<String> status)throws Exception{
        File work=new File(cache,"partial"),dest=new File(cache,libraries?"rk-20261201":"tools-2612-r2");
        Card.cleanup(work);
        if(!work.mkdirs())throw new IOException("Cannot prepare Linux runtime");
        File root=new File(work,"root");
        try{
            if(work.getUsableSpace()<(libraries?2800000000L:1400000000L))throw new IOException("Free "+(libraries?"2.8":"1.4")+" GB to prepare Linux files");
            status.accept(libraries?"Preparing graphics and ARM libraries":"Preparing Linux tools");
            try(InputStream stream=source.open(libraries?LIBS:TOOLS)){
                if(libraries){
                    Overlay.extractStation(shelf.context,stream,work,Overlay.ROCK,tools,status,new File(work,"SYSTEM"),root,false,false,true);
                }else try(InputStream map=shelf.context.getAssets().open("tools.idx")){
                    ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                    Shelf.copy(map,bytes);
                    new ToolsDisk(work,status,null).install(stream,work,BitSet.valueOf(bytes.toByteArray()));
                }
            }
            if(!ready(root,libraries,false)||(libraries&&Overlay.arm32()&&!ready(root,true,true)))throw new IOException("Incomplete Linux runtime");
            Card.cleanup(dest);
            Files.move(root.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE);
            return dest;
        }finally{Card.cleanup(work);}
    }
}
