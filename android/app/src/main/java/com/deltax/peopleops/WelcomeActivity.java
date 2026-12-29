package com.deltax.peopleops;

import android.app.Activity;
import android.content.Intent;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Bundle;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.Locale;

/** Bilingual welcome; no map or device permissions requested before entry. */
public final class WelcomeActivity extends Activity {
    private static final int PAPER=NightGlass.NIGHT, INK=NightGlass.INK, MUTED=NightGlass.SOFT;
    private static final String LEAF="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";
    private String language;
    private static final String PREF="peopleops-ui";
    static String language(Context c){return c.getSharedPreferences(PREF,MODE_PRIVATE).getString("language",Locale.getDefault().getLanguage().equals("en")?"en":"es");}
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private boolean es(){return language.equals("es");}
    private String t(String s,String e){return es()?s:e;}
    private TextView text(String s,int sp,int color,Typeface face){TextView v=new TextView(this);v.setText(s);v.setTextSize(sp);v.setTextColor(color);v.setTypeface(face);v.setGravity(Gravity.CENTER);v.setIncludeFontPadding(true);return v;}
    private GradientDrawable shape(int color,int border){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(16));d.setStroke(dp(1),border);return d;}
    @Override public void onCreate(Bundle state){super.onCreate(state);language=language(this);getWindow().setStatusBarColor(PAPER);getWindow().setNavigationBarColor(PAPER);render();}
    private void choose(String value){if(language.equals(value))return;language=value;getSharedPreferences(PREF,MODE_PRIVATE).edit().putString("language",value).apply();render();}
    private Button lang(String label,String value){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextSize(NightGlass.LABEL);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(10),0,dp(10),0);boolean on=language.equals(value);b.setBackground(NightGlass.button(this,on));b.setTextColor(INK);b.setContentDescription(value.equals("es")?"Español":"English");b.setSelected(on);b.setOnClickListener(v->choose(value));return b;}
    private void render(){
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackground(new NightGlass.Scene(this));
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(16),dp(16),dp(16),dp(16));root.setGravity(Gravity.CENTER_HORIZONTAL);scroll.addView(root,new ScrollView.LayoutParams(-1,-2));
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);TextView brand=text("PEOPLEOPS",14,INK,Typeface.create("sans-serif-medium",Typeface.NORMAL));brand.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);brand.setLetterSpacing(.12f);header.addView(brand,new LinearLayout.LayoutParams(0,dp(48),1));
        header.addView(lang("ES","es"),new LinearLayout.LayoutParams(dp(56),dp(48)));LinearLayout.LayoutParams en=new LinearLayout.LayoutParams(dp(56),dp(48));en.leftMargin=dp(8);header.addView(lang("EN","en"),en);root.addView(header,new LinearLayout.LayoutParams(-1,-2));
        ImageView logo=new ImageView(this);NightGlass.plate(logo);LinearLayout.LayoutParams logoSize=new LinearLayout.LayoutParams(dp(232),dp(112));logoSize.topMargin=dp(24);root.addView(logo,logoSize);
        View topSpace=new View(this);root.addView(topSpace,new LinearLayout.LayoutParams(1,0,1));
        TextView title=text(t("EXPLORA.\nDESCUBRE.\nCONECTA.","EXPLORE.\nDISCOVER.\nCONNECT."),NightGlass.TITLE,INK,Typeface.create("serif",Typeface.NORMAL));title.setLineSpacing(0,.98f);title.setBreakStrategy(0);title.setPadding(dp(24),dp(24),dp(24),dp(24));title.setBackground(NightGlass.card(this,32,false,true));title.setOutlineProvider(null);title.setElevation(dp(8));root.addView(title,new LinearLayout.LayoutParams(-1,-2));
        TextView message=text(t("Deja que la naturaleza sea tu guía.\nExplora nuevos territorios, descubre lo que te rodea y comparte tus aventuras. Mantente conectado con tu equipo, incluso sin Internet.","Let nature be your guide.\nExplore new territories, discover your surroundings and share your adventures. Stay connected with your team, even without Internet."),16,MUTED,Typeface.create("sans-serif",Typeface.NORMAL));message.setLineSpacing(dp(4),1.0f);message.setPadding(dp(16),dp(40),dp(16),dp(16));message.setBackground(NightGlass.card(this,32,false,false));LinearLayout.LayoutParams messageSize=new LinearLayout.LayoutParams(-1,-2);messageSize.setMargins(dp(8),-dp(24),dp(8),0);root.addView(message,messageSize);
        View bottomSpace=new View(this);root.addView(bottomSpace,new LinearLayout.LayoutParams(1,dp(16)));
        Button enter=new Button(this);enter.setText(t("Comenzar aventura  →","Start your adventure  →"));enter.setTextSize(16);enter.setAllCaps(false);enter.setTextColor(Color.WHITE);enter.setTypeface(Typeface.DEFAULT,Typeface.BOLD);enter.setPadding(dp(10),0,dp(10),0);
        byte[] bytes=Base64.decode(LEAF,Base64.DEFAULT);Bitmap bmp=BitmapFactory.decodeByteArray(bytes,0,bytes.length);Drawable bg=bmp==null?shape(0xFF31532B,0xFF31532B):new LeafDrawable(bmp,dp(16));enter.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF),bg,shape(Color.WHITE,Color.WHITE)));enter.setOnClickListener(v->{startActivity(new Intent(this,MainActivity.class));finish();});root.addView(enter,new LinearLayout.LayoutParams(-1,dp(64)));
        TextView note=text(t("Mapa mundial · GPS · Comunicación Bluetooth","World map · GPS · Bluetooth communication"),NightGlass.LABEL,MUTED,Typeface.DEFAULT);note.setPadding(0,dp(16),0,0);root.addView(note,new LinearLayout.LayoutParams(-1,-2));setContentView(scroll);
    }
    private static final class LeafDrawable extends Drawable {
        private final Bitmap bitmap;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);private final float radius;
        LeafDrawable(Bitmap b,float r){bitmap=b;radius=r;}
        @Override public void draw(Canvas c){RectF dst=new RectF(getBounds());Path path=new Path();path.addRoundRect(dst,radius,radius,Path.Direction.CW);int saved=c.save();c.clipPath(path);p.setColor(Color.WHITE);p.setAlpha(255);c.drawBitmap(bitmap,null,dst,p);p.setColor(0x66203816);c.drawRect(dst,p);c.restoreToCount(saved);}
        @Override public void setAlpha(int a){p.setAlpha(a);}
        @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
}
