package com.deltax.peopleops;
import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.widget.*;
import android.view.*;

/** AFCIA virtual route: four sequential stations, no coordinates or GPS requirement. */
final class AfciaHuntPanel extends ScrollView {
    private static final String[] ICONS={"forest","water","biodiversity","soil"};
    private final Context context;private final boolean es;private final Runnable announce;private final FieldMap map;private final SharedPreferences prefs;
    private final LinearLayout body;private final int ink;private VictoryCelebration celebration;private boolean celebrateNext=false;private int wrongChoice=-1;private String name;private int progress;private boolean rewardPending=false,arrived=false;private String feedback="";
    AfciaHuntPanel(Context c,boolean spanish,Runnable notice,FieldMap fieldMap,Runnable gps){
        super(c);context=c;es=spanish;announce=notice;map=fieldMap;prefs=c.getSharedPreferences("afcia-stations-v2",Context.MODE_PRIVATE);
        name=prefs.getString("player",c.getSharedPreferences("afcia-hunt-v1",Context.MODE_PRIVATE).getString("player",""));progress=Math.max(0,Math.min(4,prefs.getInt("progress",0)));rewardPending=prefs.getBoolean("rewardPending",false)&&progress>0;
        ink=NightGlass.INK;setFillViewport(true);body=new LinearLayout(c);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(16),dp(16),dp(16),dp(16));addView(body,new ScrollView.LayoutParams(-1,-2));render();
    }
    private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private String t(String s,String e){return es?s:e;}
    private String theme(int i){var q=AfciaChallenges.ITEMS[i];return t(q.themeEs(),q.themeEn());}
    private String reward(int i){var q=AfciaChallenges.ITEMS[i];return t(q.rewardEs(),q.rewardEn());}
    private TextView text(String s,int size,boolean bold){TextView v=new TextView(context);v.setText(s);v.setTextSize(size);v.setTextColor(ink);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setPadding(0,dp(4),0,dp(4));return v;}
    private GradientDrawable shape(int fill,int border){GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(10));d.setStroke(dp(1),border);return d;}
    private Button button(String icon,String s,Runnable action){Button b=new Button(context);b.setAllCaps(false);b.setText(s);b.setTextSize(NightGlass.BODY);b.setTextColor(Color.WHITE);b.setBackground(NightGlass.button(context,false));b.setPadding(dp(10),dp(5),dp(10),dp(5));b.setMinHeight(dp(56));if(icon!=null){ToolGlyph glyph=new ToolGlyph(icon);glyph.setBounds(0,0,dp(23),dp(23));b.setCompoundDrawables(glyph,null,null,null);b.setCompoundDrawablePadding(dp(6));}b.setOnClickListener(v->action.run());return b;}
    private void add(Button b){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(8);body.addView(b,p);}
    private void persist(){prefs.edit().putString("player",name).putInt("progress",progress).putBoolean("rewardPending",rewardPending).apply();}
    void open(){arrived=false;render();scrollTo(0,0);}
    void closed(){map.huntTarget(null);arrived=false;stopCelebration();}
    void stopCelebration(){if(celebration!=null){celebration.stop();celebration=null;}}
    void location(Location l){/* GPS remains available for the real map only. */}
    private void enterStation(){if(progress<4&&!rewardPending){arrived=true;feedback="";wrongChoice=-1;render();scrollTo(0,0);}}
    private void render(){stopCelebration();body.removeAllViews();map.huntTarget(null);
        if(name.isEmpty()){
            body.addView(text(t("BÚSQUEDA DEL TESORO · AFCIA","TREASURE HUNT · AFCIA"),NightGlass.BODY,true));
            body.addView(text(t("Recorre 4 estaciones virtuales, responde sus preguntas y gana 4 premios para convertirte en Guardián de la Resiliencia Climática.","Visit 4 virtual stations, answer their questions and earn 4 rewards to become a Climate Resilience Guardian."),NightGlass.LABEL,false));
            EditText input=new EditText(context);input.setSingleLine(true);input.setHint(t("Tu nombre","Your name"));input.setTextColor(0xFF17251D);input.setHintTextColor(0xFF53665B);input.setBackground(shape(0xFFF3F5ED,0xFF92A898));input.setPadding(dp(12),dp(10),dp(12),dp(10));input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(60)});body.addView(input,new LinearLayout.LayoutParams(-1,dp(48)));
            add(button("next",t("Comenzar aventura","Start adventure"),()->{String entered=input.getText().toString().trim();if(entered.isEmpty()){input.setError(t("Escribe tu nombre","Enter your name"));return;}name=entered;progress=0;persist();((android.view.inputmethod.InputMethodManager)context.getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(),0);render();}));return;
        }
        body.addView(text(name+" · "+t("Recorrido virtual","Virtual route")+" · "+t("Premios","Rewards")+" "+progress+"/4",NightGlass.LABEL,true));
        LinearLayout track=new LinearLayout(context);for(int i=0;i<4;i++){final int index=i;LinearLayout cell=new LinearLayout(context);cell.setOrientation(LinearLayout.VERTICAL);cell.setGravity(Gravity.CENTER);ImageView icon=new ImageView(context);ToolGlyph symbol=new ToolGlyph(ICONS[i]);symbol.setColorFilter(new android.graphics.PorterDuffColorFilter(ink,android.graphics.PorterDuff.Mode.SRC_IN));icon.setImageDrawable(symbol);icon.setAlpha(i<progress?1f:i==progress?0.9f:0.4f);cell.addView(icon,new LinearLayout.LayoutParams(dp(27),dp(27)));TextView label=text((i<progress?"✓ ":i==progress?"● ":"🔒 ")+(i+1)+". "+theme(i),NightGlass.LABEL,true);label.setGravity(Gravity.CENTER);cell.addView(label);cell.setContentDescription(theme(i)+(i<progress?t(" · Premio ganado"," · Reward earned"):i==progress?t(" · Actual"," · Current"):t(" · Bloqueada"," · Locked")));cell.setOnClickListener(v->{if(index<progress)new AlertDialog.Builder(context).setTitle(reward(index)).setMessage(t("Premio conseguido","Reward earned")).setPositiveButton("OK",null).show();else if(index==progress&&!rewardPending)enterStation();});track.addView(cell,new LinearLayout.LayoutParams(0,-2,1));}body.addView(track);
        if(rewardPending){int i=progress-1;var q=AfciaChallenges.ITEMS[i];body.addView(text(t("¡Correcto, "+name+"!","Correct, "+name+"!"),NightGlass.FIGURE,true));body.addView(text("🏅 "+reward(i),NightGlass.FIGURE,true));body.addView(text(t(q.feedbackEs(),q.feedbackEn()),NightGlass.LABEL,false));add(button("next",progress==4?t("Abrir tesoro final","Open final treasure"):t("Siguiente estación","Next station"),()->{rewardPending=false;arrived=false;feedback="";wrongChoice=-1;celebrateNext=progress==4;persist();render();scrollTo(0,0);}));return;}
        if(progress==4){
            TextView congratulations=text(t("¡FELICITACIONES, ","CONGRATULATIONS, ")+name+"!",NightGlass.FIGURE,true);congratulations.setGravity(Gravity.CENTER);body.addView(congratulations);
            celebration=new VictoryCelebration(context);celebration.setContentDescription(t("Trofeo dorado y globos de celebración","Golden trophy and celebration balloons"));body.addView(celebration,new LinearLayout.LayoutParams(-1,dp(270)));
            TextView champion=text(t("¡Eres un campeón!","You are a champion!"),NightGlass.FIGURE,true);champion.setGravity(Gravity.CENTER);body.addView(champion);
            TextView title=text(t("Guardián de la Resiliencia Climática","Climate Resilience Guardian"),NightGlass.FIGURE,true);title.setGravity(Gravity.CENTER);body.addView(title);
            TextView score=text(t("4 estaciones · 4 premios · Tesoro conquistado","4 stations · 4 rewards · Treasure won"),NightGlass.BODY,true);score.setGravity(Gravity.CENTER);body.addView(score);
            for(int i=0;i<4;i++)body.addView(text("✓ "+reward(i),NightGlass.LABEL,false));
            add(button("trophy",t("Celebrar nuevamente","Celebrate again"),()->{if(celebration!=null)celebration.start(true);}));
            add(button("user",t("Nueva partida","New game"),this::newPlayer));
            boolean sound=celebrateNext;celebrateNext=false;if(sound)celebration.start(true);return;
        }
        int index=progress;var q=AfciaChallenges.ITEMS[index];body.addView(text(t("Estación virtual ","Virtual station ")+(index+1)+"/4 · "+theme(index),NightGlass.BODY,true));
        if(!arrived){body.addView(text(t(q.clueEs(),q.clueEn()),NightGlass.LABEL,false));add(button("next",t("Entrar a la estación","Enter station"),this::enterStation));}
        else{body.addView(text(t(q.questionEs(),q.questionEn()),NightGlass.BODY,true));String[] options=es?q.optionsEs():q.optionsEn();if(!feedback.isEmpty()){TextView alert=text(feedback,NightGlass.BODY,true);alert.setTextColor(0xFF862C20);alert.setBackground(shape(0xFFFFE3D7,0xFFD98666));alert.setPadding(dp(12),dp(10),dp(12),dp(10));alert.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE);body.addView(alert);}for(int i=0;i<options.length;i++){final int choice=i;Button option=button(null,options[i],()->{if(index!=progress)return;int next=AfciaChallenges.advance(index,choice);if(next==index){wrongChoice=choice;feedback=t("Respuesta incorrecta. ¡Inténtalo nuevamente!","Incorrect answer. Try again!");render();scrollTo(0,0);announceForAccessibility(feedback);return;}progress=next;rewardPending=true;arrived=false;feedback="";wrongChoice=-1;persist();render();scrollTo(0,0);});if(i==wrongChoice)option.setBackground(shape(0xFF8C3D30,0xFFF2A893));add(option);}}
        LinearLayout actions=new LinearLayout(context);actions.addView(button("user",t("Jugador","Player"),this::newPlayer),new LinearLayout.LayoutParams(0,-2,1));actions.addView(button("chat",t("Aviso","Notice"),announce),new LinearLayout.LayoutParams(0,-2,1));body.addView(actions);
    }
    private void newPlayer(){new AlertDialog.Builder(context).setMessage(t("¿Iniciar una partida nueva? Se reemplazará la partida local.","Start a new game? The local game will be replaced.")).setNegativeButton(t("Cancelar","Cancel"),null).setPositiveButton(t("Continuar","Continue"),(d,i)->{name="";progress=0;rewardPending=false;arrived=false;feedback="";wrongChoice=-1;persist();render();}).show();}
}
