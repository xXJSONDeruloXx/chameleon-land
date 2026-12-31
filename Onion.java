package io.github.jsonderulo.chameleonland;

import android.content.Context;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.zip.*;

final class Onion {
    static final String SD="/mnt/SDCARD";
    static void unpack(Context context,File root,String archive,String... files)throws Exception{
        String lib=context.getApplicationInfo().nativeLibraryDir+"/";
        ProcessBuilder pb=new ProcessBuilder(lib+"libproot.so","-r",root.getPath(),"-w",SD,
            "-b","/proc","-b","/dev/null","-b","/dev/urandom","/usr/bin/7zz","x","-y","-bso0",archive);
        Collections.addAll(pb.command(),files);
        Map<String,String> env=pb.environment();env.clear();
        env.put("PROOT_LOADER",lib+"libproot-loader.so");
        env.put("PROOT_TMP_DIR",context.getCacheDir().getPath());
        env.put("LANG","C.UTF-8");
        Process p=pb.directory(root).redirectErrorStream(true).start();
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(p.getInputStream()))){
            String last="";
            for(String line;(line=reader.readLine())!=null;)if(!line.isEmpty())last=line;
            if(p.waitFor()!=0)throw new IOException("Unpacking "+archive+" failed. "+last);
        }finally{if(p.isAlive())p.destroyForcibly();}
        Files.delete(new File(root,"mnt/SDCARD/"+archive).toPath());
    }
    static void install(Context context,File zip,File card,File root,Consumer<String> status)throws Exception{
        String pak="miyoo/app/.tmp_update/onion.pak",retro="RetroArch/retroarch.pak";
        try(ZipFile z=new ZipFile(zip)){
            Enumeration<? extends ZipEntry> entries=z.entries();
            while(entries.hasMoreElements()){
                ZipEntry entry=entries.nextElement();
                String name=entry.getName();
                if(entry.isDirectory()||!(name.equals(pak)||name.equals(retro)||name.startsWith("miyoo/app/.tmp_update/lib/")||name.startsWith("Themes/Silky by DiMo/")))continue;
                if(name.contains("../"))throw new IOException("Invalid Onion path");
                File dest=new File(card,name);
                dest.getParentFile().mkdirs();
                try(InputStream in=z.getInputStream(entry)){Files.copy(in,dest.toPath());}
            }
        }
        status.accept("Installing Onion GameSwitcher");
        unpack(context,root,pak,".tmp_update/bin/gameSwitcher",".tmp_update/bin/prompt",".tmp_update/res",".tmp_update/config","miyoo/lib","miyoo/app/lang","miyoo/app/skin","miyoo/app/*.ttf","miyoo/app/*.otf","miyoo/app/*.ttc",
            "App/PackageManager/data/Emu/*/Emu/GB","App/PackageManager/data/Emu/*/Emu/GBC","App/PackageManager/data/Emu/*/Emu/GBA",
            "App/PackageManager/data/Emu/*/Emu/FC","App/PackageManager/data/Emu/*/Emu/SFC","App/PackageManager/data/Emu/*/Emu/MD","App/PackageManager/data/Emu/*/Emu/PSX");
        unpack(context,root,".tmp_update/config/configs.pak","RetroArch/.retroarch/retroarch.cfg","Saves/CurrentProfile");
        new File(card,"Emu").mkdirs();
        File[] packages=new File(card,"App/PackageManager/data/Emu").listFiles();
        if(packages==null)throw new IOException("Missing Onion emulator packages");
        for(String[] system:Overlay.LIBRARIES){
            String path=Overlay.romPath(Overlay.ONION,system),key=path.substring(5);
            new File(card,path).mkdirs();
            File dest=new File(card,"Emu/"+key);
            for(File dir:packages){
                File src=new File(dir,"Emu/"+key);
                if(Shelf.folder(src))Files.move(src.toPath(),dest.toPath());
            }
            if(!new File(dest,"launch.sh").setExecutable(true,true))throw new IOException("Missing Onion script for "+key);
        }
        status.accept("Installing Onion RetroArch and cores");
        List<String> files=new ArrayList<>(Arrays.asList("RetroArch/retroarch","RetroArch/.retroarch/assets/rgui"));
        for(String core:"gambatte mgba fceumm mednafen_supafaust picodrive pcsx_rearmed".split(" "))
            files.add("RetroArch/.retroarch/cores/"+core+"_libretro.*");
        unpack(context,root,retro,files.toArray(new String[0]));
        for(String path:new String[]{"RetroArch/retroarch",".tmp_update/bin/gameSwitcher",".tmp_update/bin/prompt"})
            if(!new File(card,path).setExecutable(true,true))throw new IOException("Missing "+path);
        for(String path:new String[]{"RetroArch/.retroarch/cores/gambatte_libretro.so","RetroArch/.retroarch/retroarch.cfg",".tmp_update/res/miyoo283_system.json"})
            if(!Shelf.regular(new File(card,path)))throw new IOException("Missing "+path);
        new File(card,"Saves/CurrentProfile").mkdirs();
    }
    static void index(File card,File games)throws IOException{
        Map<String,String> rows=new LinkedHashMap<>();
        for(String[] system:Overlay.LIBRARIES){
            String path=Overlay.romPath(Overlay.ONION,system);
            File folder=games==null?new File(card,path):new File(games,"ROMS/"+system[1]);
            File[] files=folder.listFiles();
            if(files==null)continue;
            Arrays.sort(files,Comparator.comparing(File::getName,String.CASE_INSENSITIVE_ORDER));
            for(File file:files){
                String name=file.getName();
                if(!Shelf.regular(file)||name.length()>120||!name.matches("[A-Za-z0-9 _().+-]+\\.(?i:"+system[0]+")"))continue;
                String key=path.substring(5),script=SD+"/Emu/"+key+"/launch.sh";
                String image=SD+"/Saves/CurrentProfile/previews/"+key+"-"+name+".png";
                // The ARMv7 preview loader uses word-aligned reads from the end of this ASCII path.
                String dir=SD+"/"+path+"/";
                String rom=dir+"///".substring(0,(-(dir.length()+name.length()))&3)+name;
                rows.put(rom,"{\"type\":5,\"label\":\""+name+"\",\"rompath\":\""+rom+"\",\"imgpath\":\""+image+"\",\"launch\":\""+script+"\"}");
            }
        }
        if(rows.isEmpty())throw new IOException("Add a ROM before starting GameSwitcher");
        File list=new File(card,"Roms/recentlist.json");
        List<String> lines=new ArrayList<>();
        if(Shelf.regular(list))for(String row:Files.readAllLines(list.toPath())){
            int start=row.indexOf("\"rompath\":\"");
            int end=row.indexOf('"',start+11);
            if(start<0||end<start+11)continue;
            String match=rows.remove(row.substring(start+11,end));
            if(match!=null)lines.add(match);
        }
        lines.addAll(rows.values());
        Files.write(list.toPath(),lines.subList(0,Math.min(lines.size(),100)));
    }
}
