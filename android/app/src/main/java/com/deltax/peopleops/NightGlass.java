package com.deltax.peopleops;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.widget.ImageView;

/** Night glass look: 8 dp spacing, four text sizes, layered translucent cards over a full-screen image. No behaviour. */
final class NightGlass {
    /** The only text sizes (sp): 14 labels, 16 body, 24 figures, 32 titles. */
    static final int LABEL=14,BODY=16,FIGURE=24,TITLE=32;
    static final int NIGHT=0xFF08140E,INK=0xFFF4F8F0,SOFT=0xFFD3DFD2,LEAF=0xFFB8D58B;
    private NightGlass(){}
    static int dp(Context c,float v){return Math.round(v*c.getResources().getDisplayMetrics().density);}
    /** Translucent card with a lit upper edge; overMap keeps labels readable over streets. */
    static Drawable card(Context c,int radius,boolean active,boolean overMap){
        int alpha=overMap?0xD9000000:0x99000000;
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,active?new int[]{0xF04F8152,0xF0355C3A}:new int[]{alpha|0x3A5A4A,alpha|0x142A20});
        d.setCornerRadius(dp(c,radius));d.setStroke(dp(c,1),active?LEAF:0x52FFFFFF);return d;
    }
    static Drawable button(Context c,boolean active){return new RippleDrawable(ColorStateList.valueOf(0x55B8D58B),card(c,16,active,true),null);}
    /** Original logo, never recoloured, on a plate of its own paper colour. */
    static void plate(ImageView logo){
        Context c=logo.getContext();GradientDrawable d=new GradientDrawable();d.setColor(c.getColor(R.color.deltax_operational_background));d.setCornerRadius(dp(c,16));
        logo.setBackground(d);logo.setPadding(dp(c,8),dp(c,4),dp(c,8),dp(c,4));logo.setImageResource(R.drawable.deltax_logo);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.setContentDescription("DeltaX — Agtech · Carbon Credits · Green Finance");
    }
    /** Dark veil under controls that float over the map. */
    static Drawable veil(boolean top){return new GradientDrawable(top?GradientDrawable.Orientation.TOP_BOTTOM:GradientDrawable.Orientation.BOTTOM_TOP,new int[]{0xE608140E,0x9908140E,0x0008140E});}
    /** Full-screen image, centre-cropped, with soft light near the top. */
    static final class Scene extends Drawable {
        private final Bitmap image;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        Scene(Context c){BitmapFactory.Options o=new BitmapFactory.Options();o.inPreferredConfig=Bitmap.Config.RGB_565;image=BitmapFactory.decodeResource(c.getResources(),R.drawable.night_canopy,o);}
        @Override public void draw(Canvas c){
            Rect b=getBounds();if(b.isEmpty())return;c.drawColor(NIGHT);p.setShader(null);p.setAlpha(255);
            if(image!=null){float s=Math.max(b.width()/(float)image.getWidth(),b.height()/(float)image.getHeight()),w=image.getWidth()*s,h=image.getHeight()*s,l=b.left+(b.width()-w)/2,t=b.top+(b.height()-h)/2;c.save();c.clipRect(b);c.drawBitmap(image,null,new RectF(l,t,l+w,t+h),p);c.restore();}
            p.setShader(new LinearGradient(0,b.top,0,b.bottom,new int[]{0x9908140E,0x3308140E,0xCC08140E},new float[]{0,.4f,1},Shader.TileMode.CLAMP));c.drawRect(b,p);
            p.setShader(new RadialGradient(b.left+b.width()*.56f,b.top+b.height()*.24f,Math.max(1,b.width()*.8f),0x40D9F0D8,0x00D9F0D8,Shader.TileMode.CLAMP));c.drawRect(b,p);p.setShader(null);
        }
        @Override public void setAlpha(int a){}
        @Override public void setColorFilter(ColorFilter f){}
        @Override public int getOpacity(){return PixelFormat.OPAQUE;}
    }
}
