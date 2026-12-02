package br.com.chatbox.app;

import android.app.Activity;
import android.os.Bundle;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.view.View;
import android.widget.*;
import android.text.InputType;
import android.util.Base64;
import java.net.URL;
import java.net.HttpURLConnection;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.MessageDigest;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private static final String API = "https://script.google.com/macros/s/AKfycbzuoWpKsoGyR8mh5_RuSnsfNZbBc9eWqms6ilRbNFH_47Xuv_dZhFzEJJsnwKaiohnC_Q/exec";
    private SharedPreferences prefs;
    private LinearLayout page;
    private boolean signedIn;
    private int fg, bg, green = Color.rgb(7,94,84);
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("chatbox_preview", MODE_PRIVATE);
        login();
    }
    private int dp(int n) { return (int)(n * getResources().getDisplayMetrics().density + .5f); }
    private void screen(String title) {
        boolean dark = prefs.getBoolean("dark", false);
        bg = dark ? 0xff171b1b : Color.WHITE;
        fg = dark ? Color.WHITE : 0xff202124;
        getWindow().setStatusBarColor(green);
        getWindow().setNavigationBarColor(green);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20),dp(24),dp(20),dp(24));
        page.setBackgroundColor(bg);
        scroll.addView(page);
        setContentView(scroll);
        TextView head = new TextView(this);
        head.setText(title); head.setTextColor(Color.WHITE); head.setTextSize(25);
        head.setBackgroundColor(green); head.setPadding(dp(16),dp(20),dp(16),dp(20));
        page.addView(head);
    }
    private TextView label(String s) {
        TextView t=new TextView(this); t.setText(s); t.setTextColor(fg); t.setTextSize(16);
        t.setPadding(0,dp(12),0,dp(8)); page.addView(t); return t;
    }
    private EditText input(String hint, boolean password) {
        EditText e=new EditText(this); e.setSingleLine(true); e.setHint(hint);
        e.setTextColor(fg); e.setHintTextColor(0xff888888);
        e.setInputType(password ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD : InputType.TYPE_CLASS_TEXT);
        page.addView(e); return e;
    }
    private void button(String s, Runnable r) {
        Button b=new Button(this); b.setText(s); b.setAllCaps(false);
        b.setTextColor(Color.WHITE); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(green));
        page.addView(b); b.setOnClickListener(v->r.run());
    }
    private void toast(String s) { Toast.makeText(this,s,Toast.LENGTH_LONG).show(); }
    private byte[] hash(String pass, byte[] salt) throws Exception {
        PBEKeySpec spec=new PBEKeySpec(pass.toCharArray(),salt,210000,256);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); }
        finally { spec.clearPassword(); }
    }
    private void login() {
        signedIn=false;
        boolean first=!prefs.contains("hash");
        screen("Chat Box");
        label("Versão de teste • acesso local neste aparelho");
        label(first?"Cadastre seu primeiro acesso":"Entre com seu usuário e senha");
        EditText user=input("Usuário",false), pass=input("Senha",true);
        EditText confirm=first?input("Confirme a senha",true):null;
        button(first?"Cadastrar e entrar":"Entrar",()->{
            String u=user.getText().toString().trim(), p=pass.getText().toString();
            try {
                if(first) {
                    if(u.isEmpty() || p.length()<8 || !p.equals(confirm.getText().toString())) {toast("Informe usuário e confirme uma senha de pelo menos 8 caracteres.");return;}
                    byte[] salt=new byte[32]; new SecureRandom().nextBytes(salt);
                    prefs.edit().putString("user",u).putString("salt",Base64.encodeToString(salt,Base64.NO_WRAP)).putString("hash",Base64.encodeToString(hash(p,salt),Base64.NO_WRAP)).apply();
                } else if(!u.equals(prefs.getString("user","")) || !MessageDigest.isEqual(hash(p,Base64.decode(prefs.getString("salt",""),Base64.DEFAULT)),Base64.decode(prefs.getString("hash",""),Base64.DEFAULT))) {toast("Usuário ou senha inválidos.");return;}
                signedIn=true; home();
            } catch(Exception e) {toast("Não foi possível autenticar neste aparelho.");}
        });
        label("Login compartilhado, biometria e recuperação de senha ainda não estão habilitados.");
    }
    private void home() {
        if(!signedIn){login();return;}
        screen(prefs.getString("company","Chat Box"));
        label("Conversas       Contatos");
        label("Nenhuma conversa sincronizada. Integração WhatsApp ainda pendente.");
        button("Configurações",this::settings);
        button("Testar comunicação com a API",()->check("status"));
        button("Verificar atualização",()->check("versao"));
        button("Sair",this::login);
    }
    private void settings() {
        screen("Configurações");
        label("Nome da empresa (local)");
        EditText company=input("Nome",false);company.setText(prefs.getString("company","Chat Box"));
        Switch dark=new Switch(this);dark.setText("Tema escuro");dark.setTextColor(fg);
        dark.setChecked(prefs.getBoolean("dark",false));page.addView(dark);
        button("Salvar",()->{String n=company.getText().toString().trim();prefs.edit().putString("company",n.isEmpty()?"Chat Box":n).putBoolean("dark",dark.isChecked()).apply();home();});
        label("Foto, funcionários, respostas automáticas e segurança compartilhada: pendentes de implementação.");
        button("Voltar",this::home);
    }
    private void check(String action) {
        TextView result=label("Consultando API...");
        new Thread(()->{
            HttpURLConnection conn=null;
            try {
                conn=(HttpURLConnection)new URL(API+"?acao="+action).openConnection();
                conn.setConnectTimeout(15000);conn.setReadTimeout(15000);
                if(conn.getResponseCode()!=200)throw new IOException();
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                try(InputStream in=conn.getInputStream()){byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){bytes.write(buf,0,n);if(bytes.size()>1048576)throw new IOException();}}
                JSONObject data=new JSONObject(bytes.toString(StandardCharsets.UTF_8.name()));
                String msg;
                if(!data.optBoolean("sucesso"))msg="A API informou um erro.";
                else if(action.equals("status"))msg=data.optBoolean("bancoConectado")?"API online • banco conectado":"API respondeu, banco não confirmado";
                else msg=data.optBoolean("versaoDisponivel")?"Versão publicada: "+data.optString("versionName")+" • instalação automática ainda não habilitada":"Nenhuma versão publicada.";
                runOnUiThread(()->result.setText(msg));
            }catch(Exception e){runOnUiThread(()->result.setText("Não foi possível consultar a API."));}
            finally{if(conn!=null)conn.disconnect();}
        }).start();
    }
    @Override public void onBackPressed(){if(signedIn)home();else super.onBackPressed();}
}
