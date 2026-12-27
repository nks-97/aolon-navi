package com.nks.aolonnavi;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.LinkedHashSet;
public final class NavText {
    private static final Pattern MANEUVER=Pattern.compile("\\b(turn|keep|merge|exit|roundabout|u.turn|continue|head|take|slight|straight|arriv\\w*|destination|ramp|bear|follow)\\b",Pattern.CASE_INSENSITIVE);
    private static final Pattern DISTANCE=Pattern.compile("\\b\\d+(?:[.,]\\d+)?\\s*(?:km|m|mi|ft|meters?|kilometers?|miles?|feet)\\b",Pattern.CASE_INSENSITIVE);
    private static final Pattern NON_NAV=Pattern.compile("^(?:navigation (?:ended|stopped)|searching for gps|finding a route|google maps|rate your trip|timeline|offline maps)$",Pattern.CASE_INSENSITIVE);
    public static String clean(CharSequence raw) {
        return raw==null?"":raw.toString().replaceAll("\\s+"," ").trim();
    }
    public static String extract(boolean ongoing, CharSequence category, CharSequence... fields) {
        // Conservative heuristic for English Maps notifications, not an official routing API.
        if(!ongoing && !"navigation".equals(clean(category))) return "";
        LinkedHashSet<String> unique=new LinkedHashSet<>();
        for(CharSequence field:fields) {
            String s=clean(field);
            if(!s.isEmpty()&&!NON_NAV.matcher(s).matches()) unique.add(s);
        }
        StringBuilder joined=new StringBuilder(); for(String s:unique){if(joined.length()>0)joined.append(" — ");joined.append(s);} String all=joined.toString();
        if(!MANEUVER.matcher(all).find()&&!DISTANCE.matcher(all).find()) return "";
        return all.length()>350?all.substring(0,350):all;
    }
    public static String firmware(byte[] b) {
        if(b==null||b.length<2||(b[0]&255)!=0xA1) return "";
        StringBuilder s=new StringBuilder();
        for(int i=1;i<b.length;i++){
            int v=b[i]&255;
            if(v==0) break;
            if(v<32||v>126) return "";
            s.append((char)v);
        }
        return s.toString();
    }
    public static String hex(byte[] b) {
        if(b==null)return "";
        StringBuilder s=new StringBuilder();
        for(byte x:b){if(s.length()>0)s.append(' ');s.append(String.format(Locale.US,"%02X",x&255));}
        return s.toString();
    }
}
