package io.github.jsonderulo.chameleonland;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;

final class ToolsDisk extends Card {
    static final int CHUNK=32768;
    final BitSet trace;
    final Path root;
    ToolsDisk(File work,Consumer<String> status,BitSet trace){
        super(status);
        root=new File(work,"install").toPath();
        this.trace=trace;
    }
    @Override ByteBuffer at(long pos,int size)throws IOException{
        if(trace!=null)trace.set((int)(pos/CHUNK),(int)((pos+size-1)/CHUNK)+1);
        return super.at(pos,size);
    }
    @Override boolean index(int[] blocks){
        if(trace==null)return false;
        for(int b:blocks)if(b>0)trace.set((int)((base+(long)b*BLOCK)/CHUNK));
        return true;
    }
    @Override boolean include(File path){
        String name=root.relativize(path.toPath()).toString().replace(File.separatorChar,'/');
        return name.isEmpty()||name.equals("usr")||name.equals("usr/share")||
            name.matches("(bin|lib|lib64|usr/bin|usr/lib|usr/share/zoneinfo)(/.*)?");
    }
    static void buildIndex(File original,File dest)throws IOException{
        BitSet bits=new BitSet();
        ToolsDisk scan=new ToolsDisk(new File("."),s->{},bits);
        scan.extractRoot(original,scan.root.toFile());
        Files.write(dest.toPath(),bits.toByteArray());
    }
}
