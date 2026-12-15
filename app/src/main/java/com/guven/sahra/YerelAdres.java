package com.guven.sahra;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Yerel ses sunucusunun adresini denetler. Yalnızca bu telefonun içine (127.0.0.1 ya da localhost) izin verilir. */
public final class YerelAdres {
    public static final String VARSAYILAN = "http://127.0.0.1:8765";
    private static final Pattern DESEN = Pattern.compile("^(?:http://)?(127\\.0\\.0\\.1|localhost)(?::(\\d{2,5}))?/?$");

    /** Geçerliyse "http://127.0.0.1:PORT" biçimini, değilse null döndürür. "8765" gibi yalnız port da kabul edilir. */
    public static String duzelt(String girdi) {
        if (girdi == null) return null;
        String s = girdi.trim().toLowerCase(java.util.Locale.ROOT);
        if (s.matches("\\d{2,5}")) s = "127.0.0.1:" + s;
        Matcher m = DESEN.matcher(s);
        if (!m.matches()) return null;
        int port = m.group(2) == null ? 8765 : Integer.parseInt(m.group(2));
        if (port < 1024 || port > 65535) return null;
        return "http://" + m.group(1) + ":" + port;
    }
}
