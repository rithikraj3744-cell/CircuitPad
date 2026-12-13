package in.circuitpad.control;
import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import android.os.Build;
import android.util.AtomicFile;
import java.io.*;

final class CarbonBackground {
    private static final int MAX_DIM=1920;
    private final Context ctx;
    private final AtomicFile file;
    private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF dest=new RectF();
    private Bitmap saved;
    CarbonBackground(Context c,String filename){
        ctx=c;
        file=new AtomicFile(new File(c.getFilesDir(),filename));
        try(FileInputStream s=file.openRead()){saved=BitmapFactory.decodeStream(s);}catch(IOException|RuntimeException ignored){}
    }
    Bitmap read(Uri uri) throws IOException {
        if(Build.VERSION.SDK_INT>=28){
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.getContentResolver(),uri),(d,info,source)->{
                d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                float ratio=Math.min(1,MAX_DIM/(float)Math.max(w,h));
                d.setTargetSize(Math.max(1,Math.round(w*ratio)),Math.max(1,Math.round(h*ratio)));
            });
        }
        BitmapFactory.Options info=new BitmapFactory.Options();info.inJustDecodeBounds=true;
        try(InputStream s=ctx.getContentResolver().openInputStream(uri)){if(s==null)throw new IOException("Image unavailable");BitmapFactory.decodeStream(s,null,info);}
        if(info.outWidth<1||info.outHeight<1)throw new IOException("Not an image");
        BitmapFactory.Options options=new BitmapFactory.Options();options.inSampleSize=1;
        while(Math.max(info.outWidth,info.outHeight)/options.inSampleSize>MAX_DIM)options.inSampleSize*=2;
        try(InputStream s=ctx.getContentResolver().openInputStream(uri)){Bitmap result=BitmapFactory.decodeStream(s,null,options);if(result==null)throw new IOException("Image could not be opened");return result;}
    }
    void save(Bitmap bitmap)throws IOException {
        FileOutputStream stream=file.startWrite();
        try{if(!bitmap.compress(Bitmap.CompressFormat.JPEG,88,stream))throw new IOException("Could not save image");file.finishWrite(stream);}
        catch(IOException|RuntimeException ex){file.failWrite(stream);throw ex;}
        saved=bitmap;
    }
    void clear(){file.delete();saved=null;}
    boolean draw(Canvas canvas,float w,float h){
        Bitmap image=saved;if(image==null||w<=0||h<=0)return false;
        float scale=Math.max(w/image.getWidth(),h/image.getHeight());
        float iw=scale*image.getWidth(),ih=scale*image.getHeight();
        dest.set((w-iw)/2,(h-ih)/2,(w+iw)/2,(h+ih)/2);
        canvas.drawBitmap(image,null,dest,paint);canvas.drawColor(0x66040609);return true;
    }
}
