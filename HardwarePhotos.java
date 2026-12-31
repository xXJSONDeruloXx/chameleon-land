package io.github.jsonderulo.chameleonland;

import android.graphics.*;
import android.util.LruCache;
import java.io.*;
import java.net.URL;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;

final class HardwarePhotos {
    private static final ExecutorService downloads=Executors.newFixedThreadPool(3);
    private static final LruCache<String,Bitmap> photos=new LruCache<String,Bitmap>(16*1024*1024){
        protected int sizeOf(String id,Bitmap bitmap){return bitmap.getAllocationByteCount();}
    };
    private static final Map<String,List<Deck>> waiting=new HashMap<>();
    private static final String RS="https://retrosizer.com/images/devices/";
    private static final String RC="https://retrocatalog.com/images/retro-handheld_fitted_";
    static String url(String model){
        switch(Shelf.hardware(model)){
            case "RG28XX-H":return RS+"rg-28xx_front.webp";
            case "RG34XX-H":return RS+"rg-34xx_front.webp";
            case "RG34XX-SP":return RS+"rg-34xxsp_front.webp";
            case "RG35XX-2024":return RC+"rg-35xx";
            case "RG35XX-H":return RS+"rg-35xx-h_front.webp";
            case "RG35XX-PLUS":return RC+"rg-35xx-plus";
            case "RG35XX-SP":return RS+"rg-35xx-sp_front.webp";
            case "RG40XX-H":return RS+"rg-40xxh_front.webp";
            case "RG40XX-V":return RS+"rg-40xxv_front.webp";
            case "RGCUBEXX":return RC+"rg-cube-xx";
            case "Miyoo Mini":return RS+"miyoo-mini_front.webp";
            case Overlay.A30:return RS+"miyoo-a30_front.webp";
            case Overlay.FLIP:return RC+"miyoo-flip";
            case Overlay.MINI:return RS+"smart-pro_front.webp";
            case Overlay.RGB:return RS+"rgb30_front.webp";
            default:return null;
        }
    }
    static void load(Deck view){
        String address=url(view.model);
        if(address==null)return;
        Bitmap bitmap=photos.get(address);
        if(bitmap!=null){view.photo=bitmap;view.invalidate();return;}
        if(waiting.containsKey(address)){waiting.get(address).add(view);return;}
        List<Deck> subscribers=new ArrayList<>();
        subscribers.add(view);waiting.put(address,subscribers);
        File dir=new File(view.getContext().getCacheDir(),"handhelds");
        android.os.Handler main=new android.os.Handler(android.os.Looper.getMainLooper());
        downloads.execute(()->{
            Bitmap loaded=null;
            try{loaded=read(dir,address);}catch(IOException|RuntimeException ignored){}
            Bitmap result=loaded;
            main.post(()->{
                waiting.remove(address);
                if(result!=null)photos.put(address,result);
                for(Deck deck:subscribers){
                    deck.photo=result;deck.invalidate();
                }
            });
        });
    }
    static Bitmap decode(File file){
        BitmapFactory.Options opts=new BitmapFactory.Options();
        opts.inJustDecodeBounds=true;
        BitmapFactory.decodeFile(file.getPath(),opts);
        if(opts.outWidth<32||opts.outHeight<32||opts.outWidth>2400||opts.outHeight>2400)return null;
        opts.inJustDecodeBounds=false;
        if(Math.max(opts.outWidth,opts.outHeight)>1200)opts.inSampleSize=2;
        return BitmapFactory.decodeFile(file.getPath(),opts);
    }
    private static Bitmap read(File dir,String address)throws IOException{
        dir.mkdirs();
        File local=new File(dir,address.substring(address.lastIndexOf('/')+1));
        if(local.isFile()){
            Bitmap cached=decode(local);
            if(cached!=null)return cached;
        }
        HttpsURLConnection http=(HttpsURLConnection)new URL(address).openConnection();
        http.setConnectTimeout(8000);http.setReadTimeout(10000);
        http.setInstanceFollowRedirects(false);
        File temp=File.createTempFile("photo-",".tmp",dir);
        try{
            if(http.getResponseCode()!=200)return null;
            try(InputStream in=http.getInputStream();OutputStream out=new FileOutputStream(temp)){
                byte[] buf=new byte[16384];int n,total=0;
                while((n=in.read(buf))!=-1){
                    if((total+=n)>1048576)return null;
                    out.write(buf,0,n);
                }
            }
            Bitmap image=decode(temp);
            if(image!=null)Files.move(temp.toPath(),local.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
            return image;
        }finally{http.disconnect();temp.delete();}
    }
}
