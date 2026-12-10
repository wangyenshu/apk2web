package a2w;

import java.util.HashMap;
import java.util.Map;

/**
 * Locale data for android.icu.util.ULocale, from CLDR (supplemental likelySubtags, aliases, the BCP 47 "u" extension
 * keys and types, and English display names), for the languages, regions and scripts in common use.
 */
public final class LocaleTables {
  private LocaleTables() {}

  /** language: its likely script and region */
  static final String LIKELY_LANGUAGE = "af=Latn_ZA,ak=Latn_GH,am=Ethi_ET,ar=Arab_EG,as=Beng_IN,ast=Latn_ES,az=Latn_AZ,ba=Cyrl_RU,"
      + "be=Cyrl_BY,bg=Cyrl_BG,bn=Beng_BD,bo=Tibt_CN,br=Latn_FR,brx=Deva_IN,bs=Latn_BA,ca=Latn_ES,ce=Cyrl_RU,ceb=Latn_PH,"
      + "chr=Cher_US,ckb=Arab_IQ,co=Latn_FR,cs=Latn_CZ,cv=Cyrl_RU,cy=Latn_GB,da=Latn_DK,de=Latn_DE,doi=Deva_IN,dv=Thaa_MV,"
      + "dz=Tibt_BT,ee=Latn_GH,el=Grek_GR,en=Latn_US,eo=Latn_001,es=Latn_ES,et=Latn_EE,eu=Latn_ES,fa=Arab_IR,ff=Latn_SN,"
      + "fi=Latn_FI,fil=Latn_PH,fo=Latn_FO,fr=Latn_FR,fur=Latn_IT,fy=Latn_NL,ga=Latn_IE,gd=Latn_GB,gl=Latn_ES,gsw=Latn_CH,"
      + "gu=Gujr_IN,gv=Latn_IM,ha=Latn_NG,haw=Latn_US,he=Hebr_IL,hi=Deva_IN,hr=Latn_HR,ht=Latn_HT,hu=Latn_HU,hy=Armn_AM,"
      + "ia=Latn_001,id=Latn_ID,ig=Latn_NG,ii=Yiii_CN,io=Latn_001,is=Latn_IS,it=Latn_IT,iu=Cans_CA,ja=Jpan_JP,jv=Latn_ID,"
      + "ka=Geor_GE,kab=Latn_DZ,kam=Latn_KE,ki=Latn_KE,kk=Cyrl_KZ,kl=Latn_GL,km=Khmr_KH,kn=Knda_IN,ko=Kore_KR,kok=Deva_IN,"
      + "ks=Arab_IN,ku=Latn_TR,kw=Latn_GB,ky=Cyrl_KG,la=Latn_VA,lb=Latn_LU,lg=Latn_UG,li=Latn_NL,ln=Latn_CD,lo=Laoo_LA,"
      + "lt=Latn_LT,luo=Latn_KE,lv=Latn_LV,mai=Deva_IN,mg=Latn_MG,mi=Latn_NZ,mk=Cyrl_MK,ml=Mlym_IN,mn=Cyrl_MN,mni=Beng_IN,"
      + "mr=Deva_IN,ms=Latn_MY,mt=Latn_MT,my=Mymr_MM,nb=Latn_NO,nds=Latn_DE,ne=Deva_NP,nl=Latn_NL,nn=Latn_NO,no=Latn_NO,"
      + "nr=Latn_ZA,nso=Latn_ZA,nv=Latn_US,ny=Latn_MW,oc=Latn_FR,om=Latn_ET,or=Orya_IN,os=Cyrl_GE,pa=Guru_IN,pl=Latn_PL,"
      + "ps=Arab_AF,pt=Latn_BR,qu=Latn_PE,rm=Latn_CH,rn=Latn_BI,ro=Latn_RO,ru=Cyrl_RU,rw=Latn_RW,sa=Deva_IN,sah=Cyrl_RU,"
      + "sat=Olck_IN,sc=Latn_IT,sco=Latn_GB,sd=Arab_PK,se=Latn_NO,sg=Latn_CF,si=Sinh_LK,sk=Latn_SK,sl=Latn_SI,sm=Latn_WS,"
      + "smn=Latn_FI,sn=Latn_ZW,so=Latn_SO,sq=Latn_AL,sr=Cyrl_RS,ss=Latn_ZA,st=Latn_ZA,su=Latn_ID,sv=Latn_SE,sw=Latn_TZ,"
      + "ta=Taml_IN,te=Telu_IN,tg=Cyrl_TJ,th=Thai_TH,ti=Ethi_ET,tk=Latn_TM,tl=Latn_PH,tn=Latn_ZA,to=Latn_TO,tr=Latn_TR,"
      + "ts=Latn_ZA,tt=Cyrl_RU,ug=Arab_CN,uk=Cyrl_UA,ur=Arab_PK,uz=Latn_UZ,ve=Latn_ZA,vi=Latn_VN,vo=Latn_001,wa=Latn_BE,"
      + "wo=Latn_SN,xh=Latn_ZA,yi=Hebr_UA,yo=Latn_NG,yue=Hant_HK,zh=Hans_CN,zu=Latn_ZA";
  /** language_region: the script, where it differs from the language's */
  static final String LIKELY_LANGUAGE_REGION = "zh_TW=Hant,zh_HK=Hant,zh_MO=Hant,sr_ME=Latn,sr_XK=Cyrl,pa_PK=Arab,uz_AF=Arab,"
      + "az_IR=Arab,az_IQ=Arab,mn_CN=Mong,sd_IN=Deva,yue_CN=Hans,ms_CN=Arab,ha_SD=Arab,ku_IQ=Arab,ku_IR=Arab";
  /** language_script: the region, where it differs from the language's */
  static final String LIKELY_LANGUAGE_SCRIPT = "zh_Hant=TW,sr_Latn=RS,pa_Arab=PK,uz_Arab=AF,uz_Cyrl=UZ,az_Arab=IR,az_Cyrl=AZ,"
      + "mn_Mong=CN,bs_Cyrl=BA,ha_Arab=NG,ms_Arab=MY,sd_Deva=IN,yue_Hans=CN,ks_Deva=IN,ff_Adlm=GN,ku_Arab=IQ";
  /** region: its likely language */
  static final String LIKELY_REGION = "AD=ca,AE=ar,AF=fa,AL=sq,AM=hy,AO=pt,AR=es,AT=de,AU=en,AZ=az,BA=bs,BD=bn,BE=nl,BG=bg,BH=ar,"
      + "BO=es,BR=pt,BY=be,CA=en,CD=sw,CH=de,CL=es,CN=zh,CO=es,CR=es,CU=es,CY=el,CZ=cs,DE=de,DK=da,DO=es,DZ=ar,EC=es,EE=et,"
      + "EG=ar,ES=es,ET=am,FI=fi,FR=fr,GB=en,GE=ka,GR=el,GT=es,HK=zh,HN=es,HR=hr,HT=ht,HU=hu,ID=id,IE=en,IL=he,IN=hi,IQ=ar,"
      + "IR=fa,IS=is,IT=it,JO=ar,JP=ja,KE=sw,KG=ky,KH=km,KR=ko,KW=ar,KZ=ru,LA=lo,LB=ar,LK=si,LT=lt,LU=fr,LV=lv,LY=ar,MA=ar,"
      + "MD=ro,ME=sr,MK=mk,MM=my,MN=mn,MO=zh,MT=mt,MX=es,MY=ms,NG=en,NI=es,NL=nl,NO=nb,NP=ne,NZ=en,OM=ar,PA=es,PE=es,PH=fil,"
      + "PK=ur,PL=pl,PR=es,PT=pt,PY=es,QA=ar,RO=ro,RS=sr,RU=ru,SA=ar,SE=sv,SG=en,SI=sl,SK=sk,SN=fr,SV=es,SY=ar,TH=th,TJ=tg,"
      + "TM=tk,TN=ar,TR=tr,TW=zh,TZ=sw,UA=uk,UG=sw,US=en,UY=es,UZ=uz,VE=es,VN=vi,XK=sq,YE=ar,ZA=en,ZW=sn,419=es";
  /** script: its likely language and region */
  static final String LIKELY_SCRIPT = "Arab=ar_EG,Armn=hy_AM,Beng=bn_BD,Cans=iu_CA,Cher=chr_US,Cyrl=ru_RU,Deva=hi_IN,Ethi=am_ET,"
      + "Geor=ka_GE,Grek=el_GR,Gujr=gu_IN,Guru=pa_IN,Hang=ko_KR,Hani=zh_CN,Hans=zh_CN,Hant=zh_TW,Hebr=he_IL,Hira=ja_JP,"
      + "Jpan=ja_JP,Kana=ja_JP,Khmr=km_KH,Knda=kn_IN,Kore=ko_KR,Laoo=lo_LA,Latn=en_US,Mlym=ml_IN,Mong=mn_CN,Mymr=my_MM,"
      + "Olck=sat_IN,Orya=or_IN,Sinh=si_LK,Taml=ta_IN,Telu=te_IN,Thaa=dv_MV,Thai=th_TH,Tibt=bo_CN,Yiii=ii_CN";
  /** scripts written right to left */
  static final String RTL_SCRIPTS = ",Adlm,Arab,Armi,Avst,Cprt,Hebr,Hung,Khar,Lydi,Mand,Mani,Mend,Narb,Nbat,Nkoo,Orkh,Palm,Phli,Phlp,"
      + "Phnx,Prti,Rohg,Samr,Sarb,Sogd,Sogo,Syrc,Thaa,Yezi,";

  /** legacy locales ICU still recognizes */
  static final String LEGACY_ALIASES = "iw,iw_IL,in,in_ID,ji,ji_001,mo,no,no_NO,no_NO_NY,sh,sh_BA,sh_CS,sh_YU,tl,tl_PH";

  /** the u extension's keys: legacy (ICU keyword) = BCP 47 */
  static final String KEYS = "calendar=ca,colalternate=ka,colbackwards=kb,colcasefirst=kf,colcaselevel=kc,"
      + "colhiraganaquaternary=kh,collation=co,colnormalization=kk,colnumeric=kn,colreorder=kr,colstrength=ks,currency=cu,"
      + "hours=hc,lb=lb,lw=lw,measure=ms,numbers=nu,timezone=tz,variabletop=vt,va=va,fw=fw,cf=cf,em=em,ss=ss,rg=rg,sd=sd,"
      + "dx=dx,mu=mu,x0=x0,d0=d0,i0=i0,k0=k0,m0=m0,s0=s0,t0=t0,h0=h0,attribute=attribute";
  /** the u extension's types that differ: key:legacy=BCP 47 */
  static final String TYPES = "ca:gregorian=gregory,ca:ethiopic-amete-alem=ethioaa,ca:islamicc=islamic-civil,"
      + "co:dictionary=dict,co:gb2312han=gb2312,co:phonebook=phonebk,co:traditional=trad,"
      + "ks:primary=level1,ks:secondary=level2,ks:tertiary=level3,ks:quaternary=level4,ks:identical=identic,"
      + "kb:yes=true,kb:no=false,kc:yes=true,kc:no=false,kh:yes=true,kh:no=false,kk:yes=true,kk:no=false,kn:yes=true,kn:no=false,"
      + "kf:no=false,ms:imperial=uksystem,va:posix=posix,"
      + "tz:America/Los_Angeles=uslax,tz:America/New_York=usnyc,tz:America/Chicago=uschi,tz:America/Denver=usden,"
      + "tz:America/Phoenix=usphx,tz:America/Anchorage=usanc,tz:Pacific/Honolulu=ushnl,tz:America/Toronto=cator,"
      + "tz:America/Vancouver=cavan,tz:America/Mexico_City=mxmex,tz:America/Sao_Paulo=brsao,tz:America/Argentina/Buenos_Aires=arbue,"
      + "tz:Europe/London=gblon,tz:Europe/Paris=frpar,tz:Europe/Berlin=deber,tz:Europe/Madrid=esmad,tz:Europe/Rome=itrom,"
      + "tz:Europe/Amsterdam=nlams,tz:Europe/Zurich=chzrh,tz:Europe/Stockholm=sesto,tz:Europe/Moscow=rumow,tz:Europe/Istanbul=trist,"
      + "tz:Europe/Kiev=uaiev,tz:Europe/Kyiv=uaiev,tz:Europe/Warsaw=plwaw,tz:Europe/Athens=grath,tz:Europe/Lisbon=ptlis,"
      + "tz:Asia/Tokyo=jptyo,tz:Asia/Shanghai=cnsha,tz:Asia/Hong_Kong=hkhkg,tz:Asia/Taipei=twtpe,tz:Asia/Seoul=krsel,"
      + "tz:Asia/Singapore=sgsin,tz:Asia/Kolkata=inccu,tz:Asia/Calcutta=inccu,tz:Asia/Dubai=aedxb,tz:Asia/Jakarta=idjkt,"
      + "tz:Asia/Bangkok=thbkk,tz:Asia/Jerusalem=jeruslm,tz:Asia/Karachi=pkkhi,tz:Asia/Manila=phmnl,tz:Asia/Tehran=irthr,"
      + "tz:Australia/Sydney=ausyd,tz:Australia/Melbourne=aumel,tz:Australia/Perth=auper,tz:Pacific/Auckland=nzakl,"
      + "tz:Africa/Cairo=egcai,tz:Africa/Johannesburg=zajnb,tz:Africa/Lagos=nglos,tz:Africa/Nairobi=kenbo,tz:Etc/UTC=utc,"
      + "tz:Etc/GMT=gmt,tz:UTC=utc,tz:GMT=gmt";

  /** English names of scripts */
  static final String SCRIPT_NAMES = "Adlm=Adlam,Arab=Arabic,Armn=Armenian,Beng=Bangla,Bopo=Bopomofo,Brai=Braille,Cans=Unified Canadian Aboriginal Syllabics,"
      + "Cher=Cherokee,Copt=Coptic,Cyrl=Cyrillic,Deva=Devanagari,Ethi=Ethiopic,Geor=Georgian,Goth=Gothic,Grek=Greek,"
      + "Gujr=Gujarati,Guru=Gurmukhi,Hanb=Han with Bopomofo,Hang=Hangul,Hani=Han,Hans=Simplified,Hant=Traditional,Hebr=Hebrew,"
      + "Hira=Hiragana,Hrkt=Japanese syllabaries,Jamo=Jamo,Jpan=Japanese,Kana=Katakana,Khmr=Khmer,Knda=Kannada,Kore=Korean,"
      + "Laoo=Lao,Latn=Latin,Mlym=Malayalam,Mong=Mongolian,Mymr=Myanmar,Nkoo=N’Ko,Olck=Ol Chiki,Orya=Odia,Rohg=Hanifi,"
      + "Runr=Runic,Sinh=Sinhala,Syrc=Syriac,Taml=Tamil,Telu=Telugu,Tfng=Tifinagh,Thaa=Thaana,Thai=Thai,Tibt=Tibetan,"
      + "Vaii=Vai,Yiii=Yi,Zinh=Inherited,Zmth=Mathematical Notation,Zsye=Emoji,Zsym=Symbols,Zxxx=Unwritten,Zyyy=Common,Zzzz=Unknown Script";
  /** English names of language variants (the "dialect" names) */
  static final String DIALECT_NAMES = "ar_001=Modern Standard Arabic,de_AT=Austrian German,de_CH=Swiss High German,"
      + "en_AU=Australian English,en_CA=Canadian English,en_GB=British English,en_US=American English,es_419=Latin American Spanish,"
      + "es_ES=European Spanish,es_MX=Mexican Spanish,fa_AF=Dari,fr_CA=Canadian French,fr_CH=Swiss French,nds_NL=Low Saxon,"
      + "nl_BE=Flemish,pt_BR=Brazilian Portuguese,pt_PT=European Portuguese,ro_MD=Moldavian,sw_CD=Congo Swahili,"
      + "zh_Hans=Simplified Chinese,zh_Hant=Traditional Chinese";
  /** English names of keywords and their values */
  static final String KEY_NAMES = "calendar=Calendar,cf=Currency Format,colalternate=Ignore Symbols Sorting,"
      + "colbackwards=Reversed Accent Sorting,colcasefirst=Uppercase/Lowercase Ordering,colcaselevel=Case Sensitive Sorting,"
      + "collation=Sort Order,colnormalization=Normalized Sorting,colnumeric=Numeric Sorting,colstrength=Sorting Strength,"
      + "currency=Currency,hours=Hour Cycle (12 vs 24),lb=Line Break Style,measure=Measurement System,numbers=Numbers,"
      + "timezone=Time Zone,va=Locale Variant,x=Private-Use";
  static final String TYPE_NAMES = "calendar:buddhist=Buddhist Calendar,calendar:chinese=Chinese Calendar,"
      + "calendar:coptic=Coptic Calendar,calendar:dangi=Dangi Calendar,calendar:ethiopic=Ethiopic Calendar,"
      + "calendar:ethiopic-amete-alem=Ethiopic Amete Alem Calendar,calendar:gregorian=Gregorian Calendar,"
      + "calendar:hebrew=Hebrew Calendar,calendar:indian=Indian National Calendar,calendar:islamic=Hijri Calendar,"
      + "calendar:islamic-civil=Hijri Calendar (tabular, civil epoch),calendar:islamic-umalqura=Hijri Calendar (Umm al-Qura),"
      + "calendar:iso8601=ISO-8601 Calendar,calendar:japanese=Japanese Calendar,calendar:persian=Persian Calendar,"
      + "calendar:roc=Minguo Calendar,collation:big5han=Traditional Chinese Sort Order - Big5,collation:dictionary=Dictionary Sort Order,"
      + "collation:ducet=Default Unicode Sort Order,collation:emoji=Emoji Sort Order,collation:eor=European Ordering Rules,"
      + "collation:gb2312han=Simplified Chinese Sort Order - GB2312,collation:phonebook=Phonebook Sort Order,"
      + "collation:phonetic=Phonetic Sort Order,collation:pinyin=Pinyin Sort Order,collation:search=General-Purpose Search,"
      + "collation:standard=Standard Sort Order,collation:stroke=Stroke Sort Order,collation:traditional=Traditional Sort Order,"
      + "collation:unihan=Radical-Stroke Sort Order,collation:zhuyin=Zhuyin Sort Order,"
      + "hours:h11=12 Hour System (0–11),hours:h12=12 Hour System (1–12),hours:h23=24 Hour System (0–23),hours:h24=24 Hour System (1–24),"
      + "measure:metric=Metric System,measure:uksystem=Imperial Measurement System,measure:ussystem=US Measurement System,"
      + "numbers:arab=Arabic-Indic Digits,numbers:arabext=Extended Arabic-Indic Digits,numbers:beng=Bangla Digits,"
      + "numbers:deva=Devanagari Digits,numbers:fullwide=Full-Width Digits,numbers:gujr=Gujarati Digits,numbers:guru=Gurmukhi Digits,"
      + "numbers:hanidec=Chinese Decimal Numerals,numbers:khmr=Khmer Digits,numbers:knda=Kannada Digits,numbers:laoo=Lao Digits,"
      + "numbers:latn=Western Digits,numbers:mlym=Malayalam Digits,numbers:mymr=Myanmar Digits,numbers:orya=Odia Digits,"
      + "numbers:roman=Roman Numerals,numbers:tamldec=Tamil Digits,numbers:telu=Telugu Digits,numbers:thai=Thai Digits,"
      + "numbers:tibt=Tibetan Digits,va:posix=POSIX Compliant Locale";

  /** a region's calendars, preferred first (CLDR calendarPreferenceData, a2w.IcuData) */
  public static String[] calendarPreferences(String region) {
    Map<String, String> m = semicolonMap(IcuData.CALENDAR_PREFERENCES);
    String v = m.get(region);
    return (v != null ? v : m.get("001")).split(" ");
  }
  /**
   * {first day, minimal days in first week, weekend onset day, onset millis, weekend cease day, cease millis} (CLDR
   * weekData, a2w.IcuData)
   */
  public static int[] weekData(String region) {
    Map<String, String> m = semicolonMap(IcuData.WEEK_DATA);
    String v = m.get(region);
    String[] f = (v != null ? v : m.get("001")).split(" ");
    int[] r = new int[f.length];
    for (int i = 0; i < f.length; i++) r[i] = Integer.parseInt(f[i]);
    return r;
  }
  /** era start dates of a calendar type (y, m, d; null for "from the beginning"); tentative ones last */
  public static String[] eras(String calType) {
    String v = semicolonMap(IcuData.ERAS).get(calType);
    return v == null ? new String[0] : v.split(" ");
  }
  /** a table of name=value entries separated by ';' */
  public static synchronized Map<String, String> semicolonMap(String table) {
    String id = System.identityHashCode(table) + ";";
    Map<String, String> m = maps.get(id);
    if (m == null) {
      m = new HashMap<>();
      for (String e : table.split(";")) {
        int i = e.indexOf('=');
        if (i > 0) m.put(e.substring(0, i), e.substring(i + 1));
      }
      maps.put(id, m);
    }
    return m;
  }

  private static final HashMap<String, Map<String, String>> maps = new HashMap<>();
  /** a table as a map; reverse: values to keys (the first key for a value) */
  public static synchronized Map<String, String> map(String table, boolean reverse) {
    String id = System.identityHashCode(table) + (reverse ? "r" : "");
    Map<String, String> m = maps.get(id);
    if (m == null) {
      m = new HashMap<>();
      for (String e : table.split(",")) {
        int i = e.indexOf('=');
        if (i <= 0) continue;
        String k = e.substring(0, i), v = e.substring(i + 1);
        if (reverse) { if (!m.containsKey(v)) m.put(v, k); } else m.put(k, v);
      }
      maps.put(id, m);
    }
    return m;
  }
  public static Map<String, String> likelyLanguage() { return map(LIKELY_LANGUAGE, false); }
  public static Map<String, String> likelyLanguageRegion() { return map(LIKELY_LANGUAGE_REGION, false); }
  public static Map<String, String> likelyLanguageScript() { return map(LIKELY_LANGUAGE_SCRIPT, false); }
  public static Map<String, String> likelyRegion() { return map(LIKELY_REGION, false); }
  public static Map<String, String> likelyScript() { return map(LIKELY_SCRIPT, false); }
  public static boolean rtlScript(String script) { return script.length() == 4 && RTL_SCRIPTS.contains("," + script + ","); }
  /** CLDR's aliases (a2w.IcuData), and POSIX's "C" */
  public static synchronized Map<String, String> languageAliases() {
    Map<String, String> m = map(IcuData.LANGUAGE_ALIASES, false);
    m.put("c", "en_US_POSIX");
    m.put("posix", "en_US_POSIX");
    return m;
  }
  /** a deprecated region's replacement (the first, where it split) */
  public static Map<String, String> regionAliases() { return map(IcuData.TERRITORY_ALIASES, false); }
  public static Map<String, String> scriptAliases() { return map(IcuData.SCRIPT_ALIASES, false); }
  public static String[] legacyAliases() { return LEGACY_ALIASES.split(","); }
  public static Map<String, String> legacyToBcpKey() { return map(KEYS, false); }
  public static Map<String, String> bcpToLegacyKey() { return map(KEYS, true); }
  private static Map<String, String> legacyTypes, bcpTypes;
  private static synchronized void types() {
    if (legacyTypes != null) return;
    legacyTypes = new HashMap<>();
    bcpTypes = new HashMap<>();
    for (String e : TYPES.split(",")) {
      int c = e.indexOf(':'), i = e.indexOf('=');
      String key = e.substring(0, c), legacy = e.substring(c + 1, i), bcp = e.substring(i + 1);
      legacyTypes.put(key + ":" + legacy.toLowerCase(java.util.Locale.ROOT), bcp);
      if (!bcpTypes.containsKey(key + ":" + bcp)) bcpTypes.put(key + ":" + bcp, legacy);
    }
  }
  /** a legacy type's BCP 47 type, for a BCP 47 key (null: none listed) */
  public static String bcpType(String bcpKey, String legacyType) { types(); return legacyTypes.get(bcpKey + ":" + legacyType.toLowerCase(java.util.Locale.ROOT)); }
  /** a BCP 47 type's legacy type, for a BCP 47 key (null: none listed) */
  public static String legacyType(String bcpKey, String bcpType) { types(); return bcpTypes.get(bcpKey + ":" + bcpType.toLowerCase(java.util.Locale.ROOT)); }
  public static Map<String, String> scriptNames() { return map(SCRIPT_NAMES, false); }
  public static Map<String, String> dialectNames() { return map(DIALECT_NAMES, false); }
  public static Map<String, String> keyNames() { return map(KEY_NAMES, false); }
  public static Map<String, String> typeNames() { return map(TYPE_NAMES, false); }
}
