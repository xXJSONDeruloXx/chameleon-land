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
        if(!pref.getBoolean("deviceShelf",false))upgradeDevices();
    }
    void upgradeDevices(){
        SharedPreferences.Editor edit=pref.edit();
        for(String id:list(false)){
            String unit=machine(id);
            if(!unit.equals(id)){
                if(id.equals(current()))edit.putString(unit+".inserted",id);
                continue;
            }
            unit="unit:"+id;
            edit.putString(unit+".model",model(id)).putString(unit+".inserted",id).putString(id+".unit",unit);
            if(current().equals(id))edit.putString("emptyUnit",unit);
            for(String key:new String[]{".device",".screen",".tall",".wide",".sd"})
                if(pref.contains(id+key))edit.putString(unit+key,pref.getString(id+key,""));
            for(String key:new String[]{".form",".color",".orientation",".size",".alpha"})
                if(pref.contains(id+key))edit.putInt(unit+key,pref.getInt(id+key,0));
            for(String key:new String[]{".pad",".swap",".saves"})
                if(pref.contains(id+key))edit.putBoolean(unit+key,pref.getBoolean(id+key,false));
        }
        edit.putBoolean("deviceShelf",true).apply();
    }
    File dir(String id){
        if(!id.matches("first|[0-9a-f-]{36}"))throw new IllegalArgumentException("Invalid card");
        return new File(cards,id);
    }
    String current(){return pref.getString("current","");}
    String slotOwner(){String id=current();return id.isEmpty()?machine(id):id;}
    String machine(String id){
        return id.isEmpty()?pref.getString("emptyUnit",""):pref.getString(id+".unit",id);
    }
    static String hardware(String model){return model.split(" / ")[0];}
    String label(String unit){return pref.getString(unit+".device",hardware(model(unit)));}
    ArrayList<String> units(){
        ArrayList<String> items=new ArrayList<>();
        for(String key:pref.getAll().keySet())if(key.startsWith("unit:")&&key.endsWith(".model"))
            items.add(key.substring(0,key.length()-6));
        items.sort(Comparator.comparing(this::label,String.CASE_INSENSITIVE_ORDER));
        return items;
    }
    String inserted(String unit){
        String id=pref.getString(unit+".inserted","");
        if(id.isEmpty()&&unit.equals(machine(current())))id=current();
        return !id.isEmpty()&&unit.equals(machine(id))&&hardware(model(id)).equals(hardware(model(unit)))&&dir(id).isDirectory()?id:"";
    }
    void openUnit(String unit){
        pref.edit().putString("emptyUnit",unit).putString("current",inserted(unit)).apply();
    }
    void customUnit(String model,String name){
        String unit="unit:"+UUID.randomUUID();
        pref.edit().putString(unit+".model",model).putString(unit+".device",name).apply();
        openUnit(unit);
    }
    void forgetUnit(String unit){
        if(!unit.startsWith("unit:"))return;
        SharedPreferences.Editor edit=pref.edit();
        if(unit.equals(machine(current())))edit.remove("current").remove("emptyUnit");
        for(Map.Entry<String,?> item:pref.getAll().entrySet())
            if(item.getKey().startsWith(unit+".")||unit.equals(item.getValue())&&item.getKey().endsWith(".unit"))edit.remove(item.getKey());
        edit.apply();
    }
    void eject(String id){
        SharedPreferences.Editor edit=pref.edit().remove(machine(id)+".inserted");
        if(id.equals(current()))edit.remove("current");
        edit.apply();
    }
    void selectUnit(String model){
        String unit="unit:"+hardware(model);
        pref.edit().putString(unit+".model",model).apply();
        openUnit(unit);
    }
    void selectSystem(SharedPreferences.Editor edit,String id,String target){
        String unit=machine(current());
        if(unit.startsWith("unit:")&&hardware(model(unit)).equals(hardware(target))){
            edit.putString(id+".unit",unit);
            if(!pref.contains(id+".sd")&&!game(unit).isEmpty()){
                edit.putString(id+".sd",game(unit)).putBoolean(id+".saves",pref.getBoolean(unit+".saves",false));
            }
        }else{
            unit=machine(id);
            if(unit.equals(id)&&model(id).isEmpty()){
                unit="unit:"+hardware(target);
                if(model(unit).isEmpty())edit.putString(unit+".model",target);
                edit.putString(id+".unit",unit);
                if(!game(unit).isEmpty())edit.putString(id+".sd",game(unit)).putBoolean(id+".saves",pref.getBoolean(unit+".saves",false));
            }
        }
        String prior=machine(id);
        if(!prior.equals(unit)&&id.equals(pref.getString(prior+".inserted","")))edit.remove(prior+".inserted");
        if(unit.startsWith("unit:"))edit.putString("emptyUnit",unit).putString(unit+".inserted",id);
        else edit.remove("emptyUnit");
        edit.putString("current",id);
    }
    void insert(String id){
        SharedPreferences.Editor edit=pref.edit();
        selectSystem(edit,id,model(id));edit.apply();
    }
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
        if(!model.equals("data"))selectSystem(p,id,model);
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
            if(key.startsWith(id+".")||((key.endsWith(".sd")||key.endsWith(".inserted")||key.equals("current"))&&id.equals(pref.getString(key,""))))edit.remove(key);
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
    static Intent gamePicker(){
        return new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
    }
    String importGames(Intent result,File home,File games,String model)throws IOException{
        Set<Uri> files=new LinkedHashSet<>();
        ClipData batch=result.getClipData();
        if(batch!=null)for(int i=0;i<batch.getItemCount();i++)files.add(batch.getItemAt(i).getUri());
        if(result.getData()!=null)files.add(result.getData());
        int count=0,ports=0;
        String problem="";
        for(Uri uri:files){
            try{
                if(importOne(uri,home,games,model))ports++;
                count++;
            }catch(Exception e){
                problem=e instanceof FileAlreadyExistsException?"A file with this name already exists":e.getMessage();
            }
        }
        if(count==0)throw new IOException(problem==null||problem.isEmpty()?"No files imported":problem);
        return "Imported "+count+" of "+files.size()+(ports>0?" • Open PortMaster for queued ZIPs":"")+(count<files.size()?" • "+problem:"");
    }
    boolean importOne(Uri uri,File home,File games,String model)throws IOException{
        ContentResolver resolver=context.getContentResolver();
        String name;
        try(android.database.Cursor c=resolver.query(uri,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c==null||!c.moveToFirst())throw new IOException("No filename");
            name=c.getString(0).replaceAll("[^A-Za-z0-9 _.()+-]","_");
        }
        if(name.startsWith(".")||name.length()>120)throw new IOException("Invalid filename");
        String lower=name.toLowerCase(Locale.ROOT);
        boolean zip=home!=null&&!Overlay.supported(model)&&lower.endsWith(".zip");
        File folder;
        long limit=268435456L;
        boolean gb=false;
        if(zip)folder=new File(home,"root/mnt/mmc/MUOS/PortMaster/autoinstall");
        else{
            String[] library=Overlay.library(lower);
            gb=library[3].matches("GB|GBC");
            limit=library[3].equals("PS")?4294967296L:gb?8388608L:67108864L;
            folder=games!=null?new File(games,"ROMS/"+library[1]):new File(home,"root/"+Overlay.medium(model)+(Overlay.supported(model)?"/"+Overlay.romPath(model,library):"/ROMS/"+library[1]));
        }
        folder.mkdirs();
        File dest=new File(folder,name);
        if(dest.exists())throw new FileAlreadyExistsException(name);
        File temp=File.createTempFile("import-",".tmp",context.getCacheDir());
        try{
            try(InputStream in=resolver.openInputStream(uri);OutputStream out=new FileOutputStream(temp)){
                long total=0;
                int n;byte[] b=new byte[65536];
                while((n=in.read(b))!=-1){
                    if((total+=n)>limit||temp.getUsableSpace()<256000000L)throw new IOException("File too large or not enough storage");
                    out.write(b,0,n);
                }
                if(total==0||gb&&(total<32768||total%16384!=0))throw new IOException("Invalid size");
            }
            Files.move(temp.toPath(),dest.toPath());return zip;
        }finally{temp.delete();}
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
            if(!data){z.putNextEntry(new ZipEntry("platform/"+Overlay.title(model(id))+".txt"));z.closeEntry();}
            if(data){
                for(String part:new String[]{"ROMS","MUOS","Saves","States"})pack(z,slot,part);
            }else if(Overlay.station(model(id))){
                File sd=new File(slot,"root/"+Overlay.medium(model(id)));
                for(String[] lib:Overlay.LIBRARIES)pack(z,sd,Overlay.romPath(Overlay.ROCK,lib));
                for(String part:new String[]{"saves","savestates"})pack(z,sd,part);
            }else if(Overlay.supported(model(id))){
                File sd=new File(slot,"root/"+Overlay.medium(model(id)));
                for(String part:new String[]{"Saves",Overlay.SPRUCE.equals(model(id))||Overlay.ONION.equals(model(id))?"BIOS":"Bios","Roms",".userdata"})pack(z,sd,part);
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
                String platform="";
                while((e=z.getNextEntry())!=null){
                    String path=e.getName();
                    if(path.equals("platform/MinUI.txt"))platform="MinUI";
                    if(path.equals("platform/NextUI.txt"))platform="NextUI";
                    if(path.equals("platform/spruceOS.txt"))platform="spruceOS";
                    if(path.equals("platform/ROCKNIX.txt"))platform="ROCKNIX";
                    if(path.equals("platform/KNULLI.txt"))platform="KNULLI";
                    if(path.equals("platform/Batocera.txt"))platform="Batocera";
                    if(path.equals("platform/ArkOS.txt"))platform="ArkOS";
                    if(path.equals("platform/Allium.txt"))platform="Allium";
                    if(path.equals("platform/Onion.txt"))platform="Onion";
                    if((platform.equals("Allium")||platform.equals("Onion"))&&path.startsWith("Saves/CurrentProfile/"))path="States/"+platform+"/"+path.substring(6);
                    boolean station=platform.equals("ROCKNIX")||platform.equals("KNULLI")||platform.equals("Batocera")||platform.equals("ArkOS");
                    if(station&&(path.startsWith("saves/")||path.startsWith("savestates/")))path="States/"+platform+"/"+path;
                    if(platform.equals("spruceOS")&&path.startsWith("Saves/")){
                        if(path.startsWith("Saves/saves/")||path.startsWith("Saves/states/"))path="States/spruceOS/"+path.substring(6);
                        else continue;
                    }
                    if(path.startsWith("mnt/mmc/"))path=path.substring(8);
                    for(String[] lib:Overlay.LIBRARIES){
                        String prefix="Roms/"+lib[platform.equals("spruceOS")||platform.equals("Allium")?3:2]+"/";
                        if(platform.equals("Onion"))prefix=Overlay.romPath(Overlay.ONION,lib)+"/";
                        if(station)prefix=Overlay.romPath(Overlay.ROCK,lib)+"/";
                        if(path.startsWith(prefix)){path="ROMS/"+lib[1]+"/"+path.substring(prefix.length());break;}
                        String shared=".userdata/shared/";
                        if(!platform.isEmpty()&&(path.startsWith(shared+lib[3]+"-"+lib[4]+"/")||path.startsWith(shared+".minui/"+lib[3]+"/"))){
                            path="States/"+platform+"/"+path.substring(shared.length());break;
                        }
                    }
                    if(e.isDirectory()||!(path.startsWith("ROMS/")||path.startsWith("States/")||path.startsWith("Saves/")||path.startsWith("MUOS/save/")||path.startsWith("MUOS/pickles/")))continue;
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
