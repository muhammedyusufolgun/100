package com.olgun.yuz.metin;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;

/** Private IPC: settings are read and written in the monitor process. */
public final class SpeechSettings extends ContentProvider {
    static final Uri URI=Uri.parse("content://com.olgun.yuz.metin.speech");
    static final String CONNECTED="connected_text",FULL="full_text",COLOR="indicator_color";
    static final String DEFAULT_CONNECTED="Bismillah",DEFAULT_FULL="Elhamdülillah. Şarj yüzde yüz.";
    static SharedPreferences open(Context context){
        return context.createDeviceProtectedStorageContext().getSharedPreferences("speech_settings",Context.MODE_PRIVATE);
    }
    static int indicatorColor(Context context){return IndicatorPalette.sanitize(open(context).getInt(COLOR,IndicatorPalette.DEFAULT));}
    @Override public boolean onCreate(){return true;}
    @Override public Bundle call(String method,String arg,Bundle extras){
        if(android.os.Binder.getCallingUid()!=android.os.Process.myUid())throw new SecurityException();
        SharedPreferences prefs=open(getContext());
        Bundle result=new Bundle();
        if("read".equals(method)){
            result.putString(CONNECTED,prefs.getString(CONNECTED,DEFAULT_CONNECTED));
            result.putString(FULL,prefs.getString(FULL,DEFAULT_FULL));
            result.putInt(COLOR,indicatorColor(getContext()));
        }else if("save".equals(method)&&extras!=null){
            String first=extras.getString(CONNECTED),second=extras.getString(FULL);
            int color=extras.getInt(COLOR,indicatorColor(getContext()));
            result.putBoolean("saved",first!=null&&second!=null&&first.length()<=1000&&second.length()<=1000
                    &&IndicatorPalette.valid(color)&&prefs.edit().putString(CONNECTED,first).putString(FULL,second).putInt(COLOR,color).commit());
        }else throw new IllegalArgumentException("Unknown operation");
        return result;
    }
    @Override public Cursor query(Uri u,String[] p,String s,String[] a,String o){throw new UnsupportedOperationException();}
    @Override public String getType(Uri u){return null;}
    @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
    @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
}
