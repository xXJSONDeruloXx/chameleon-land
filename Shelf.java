package io.github.jsonderulo.chameleonland;
import android.content.*;
import android.net.Uri;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

final class Shelf {
    final File cards;
    final SharedPreferences pref;
    final Context context;
    final Map<String,String> hashes=new LinkedHashMap<>();
    Shelf(Context c){
        context=c;cards=new File(c.getFilesDir(),"cards");cards.mkdirs();
        pref=c.getSharedPreferences("shelf",0);
        try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getAssets().open("profiles.txt")))){
            String line;
            while((line=r.readLine())!=null){String[] v=line.split(" ");hashes.put(v[0],v[1]);}
        }catch(IOException e){throw new IllegalStateException(e);}
        File old=new File(c.getFilesDir(),"root");
        if(old.isDirectory()){
            File first=dir("first");first.mkdirs();
            if(old.renameTo(new File(first,"root")))register("first","RG35XX-H","Supernova");
        }
    }
    File dir(String id){
        if(!id.matches("first|[0-9a-f-]{36}"))throw new IllegalArgumentException("Invalid card");
        return new File(cards,id);
    }
    String current(){return pref.getString("current","");}
    int orientation(String id){return new int[]{-1,1,0}[pref.getInt(id+".orientation",0)];}
    void display(android.app.Activity activity,android.view.View content,String id){
        android.widget.FrameLayout outer=new android.widget.FrameLayout(activity);
        outer.setBackgroundColor(Bench.INK);
        outer.addView(content,new android.widget.FrameLayout.LayoutParams(-1,-1,android.view.Gravity.CENTER));
        int mode=orientation(id);
        outer.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int w=r-l,h=b-t;
            android.view.ViewGroup.LayoutParams lp=content.getLayoutParams();
            // Some handheld launchers force a landscape window even for portrait apps.
            int width=mode==1&&w>h?Math.min(w,Math.max(h*9/16,(int)(320*activity.getResources().getDisplayMetrics().density))):-1;
            int height=mode==0&&h>w?w*9/16:-1;
            if(lp.width!=width||lp.height!=height){lp.width=width;lp.height=height;content.setLayoutParams(lp);}
        });
        activity.setContentView(outer);
    }
    String model(String id){return pref.getString(id+".model","");}
    String name(String id){return pref.getString(id+".name","");}
    String game(String id){return pref.getString(id+".sd","");}
    void set(String key,String value){pref.edit().putString(key,value).apply();}
    void register(String id,String model,String name){
        SharedPreferences.Editor p=pref.edit().putString(id+".model",model).putString(id+".name",name);
        if(!model.equals("data"))p.putString("current",id);
        p.commit();
    }
    ArrayList<String> list(boolean data){
        ArrayList<String> ids=new ArrayList<>();
        File[] files=cards.listFiles();
        if(files!=null)for(File f:files){
            String id=f.getName();
            if(!model(id).isEmpty()&&data==model(id).equals("data"))ids.add(id);
        }
        ids.sort(Comparator.comparing(this::name));return ids;
    }
    String createData(String label)throws IOException{
        String id=UUID.randomUUID().toString();
        File slot=dir(id);
        for(String part:new String[]{"ROMS","MUOS/save","MUOS/pickles"})
            if(!new File(slot,part).mkdirs())throw new IOException("Cannot allocate games card");
        register(id,"data",label);return id;
    }
    void delete(String id)throws IOException{
        Card.cleanup(dir(id));
        SharedPreferences.Editor edit=pref.edit();
        for(String key:pref.getAll().keySet()){
            if(key.startsWith(id+".")||((key.endsWith(".sd")||key.equals("current"))&&id.equals(pref.getString(key,""))))edit.remove(key);
        }
        edit.apply();
    }
    static boolean regular(File f){return Files.isRegularFile(f.toPath(),LinkOption.NOFOLLOW_LINKS);}
    static boolean folder(File f){return Files.isDirectory(f.toPath(),LinkOption.NOFOLLOW_LINKS);}
    static long size(File f){
        if(regular(f))return f.length();
        long result=0;
        if(folder(f)){
            File[] children=f.listFiles();
            if(children!=null)for(File item:children)result+=size(item);
        }
        return result;
    }
    static void copy(InputStream in,OutputStream out)throws IOException{
        byte[] bytes=new byte[65536];int count;
        while((count=in.read(bytes))!=-1)out.write(bytes,0,count);
    }
    void pack(ZipOutputStream out,File root,String path)throws IOException{
        File item=new File(root,path);
        if(folder(item)){
            String[] children=item.list();
            if(children==null)throw new IOException("Cannot read "+path);
            for(String child:children)pack(out,root,path+"/"+child);
        }else if(regular(item)){
            out.putNextEntry(new ZipEntry(path));
            try(InputStream in=new FileInputStream(item)){copy(in,out);}
            out.closeEntry();
        }
    }
    void backup(String id,Uri uri)throws IOException{
        File slot=dir(id);
        boolean data=model(id).equals("data");
        try(ZipOutputStream z=new ZipOutputStream(new BufferedOutputStream(Objects.requireNonNull(context.getContentResolver().openOutputStream(uri,"wt"))))){
            z.setLevel(1);
            z.putNextEntry(new ZipEntry("card.txt"));
            z.write((name(id)+"\n"+model(id)+"\n").getBytes());z.closeEntry();
            if(data){
                pack(z,slot,"ROMS");pack(z,slot,"MUOS");pack(z,slot,"Saves");
            }else if(Overlay.supported(model(id))){
                File sd=new File(slot,model(id).equals(Overlay.MINI)?"root/mnt/SDCARD":"root/mnt/sdcard");
                for(String part:new String[]{"Saves","Bios","Roms",".userdata"})pack(z,sd,part);
            }else{
                File root=new File(slot,"root");
                for(String part:new String[]{"mnt/mmc","opt/muos/config","opt/muos/share/info/content","opt/muos/share/info/config","root"})
                    pack(z,root,part);
            }
        }
    }
    String restore(Uri uri,String name)throws IOException{
        String id=UUID.randomUUID().toString();
        File slot=dir(id);
        if(!slot.mkdir())throw new IOException("Cannot create card");
        try{
            int entries=0;
            try(ZipInputStream z=new ZipInputStream(new BufferedInputStream(Objects.requireNonNull(context.getContentResolver().openInputStream(uri))))){
                ZipEntry e;
                while((e=z.getNextEntry())!=null){
                    String path=e.getName();
                    if(path.startsWith("mnt/mmc/"))path=path.substring(8);
                    path=path.replace("Roms/Game Boy (GB)/","ROMS/Nintendo Game Boy/").replace("Roms/Game Boy Color (GBC)/","ROMS/Nintendo Game Boy Color/");
                    if(e.isDirectory()||!(path.startsWith("ROMS/")||path.startsWith("Saves/")||path.startsWith("MUOS/save/")||path.startsWith("MUOS/pickles/")))continue;
                    File dest=new File(slot,path);
                    if(path.contains("..")||!dest.getCanonicalPath().startsWith(slot.getCanonicalPath()+"/")||!dest.getParentFile().isDirectory()&&!dest.getParentFile().mkdirs()||!dest.createNewFile())throw new IOException("Unsafe or duplicate backup path");
                    try(OutputStream out=new FileOutputStream(dest)){
                        byte[] buf=new byte[65536];int n;
                        while((n=z.read(buf))!=-1){
                            if(slot.getUsableSpace()<256000000L)throw new IOException("Not enough free space");
                            out.write(buf,0,n);
                        }
                    }
                    entries++;
                }
            }
            if(entries==0)throw new IOException("No games or saves in this backup");
            for(String path:new String[]{"ROMS","MUOS/save","MUOS/pickles"})new File(slot,path).mkdirs();
            register(id,"data",name);return id;
        }catch(Exception e){Card.cleanup(slot);throw e;}
    }
}
