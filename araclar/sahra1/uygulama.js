/* Uygulama köprüsü: robot.html ile aynı işlevler (robot, robotIsik, robotYazi, robotTepki) ve robotAyar */
const tuval=document.getElementById('tuval');let motor=null,R=null;
const S={durum:'idle',renk:'beyaz',kip:'rastgele',konusuyor:false,
 poz:'oto',hareket:'suzul',yon:0,donus:'sabit',agiz:'oto',eller:true,hiz:100};
let isik=null,tepki=null,yazi='',yaziBas=0,surukle=0,surukleAn=0;
/* göz ifadelerinin süreleri (robot.html ile aynı), saniye */
const SURE={heart:2.2,wink:1.1,side:1.7,happy:1.6,wow:1.5,sleepy:3,roll:1.7,angry:1.5,sad:2.6,star:2.2,dizzy:1.8,laugh:1.7,scan:1.9,cool:2.4,music:2.4,think:2.4,suspect:2.6,pixel:2,xeyes:1.6,excited:1.5};
/* Otomatik el-kol: ara sıra bir hareket ve ona uyan göz */
const JESTLER=[['selam','happy'],['kalp','heart'],['begen','wink'],['dusun','think'],['dans','music'],['bilmem','suspect'],['cifte','star'],['kucak','happy'],['sevinc','excited'],['zafer','cool'],['alkis','laugh']];
/* dokunma tepkileri: [süre, göz, el-kol, hareket] */
const TEPKILER={
 tut:[1.2,'wow','sevinc','sabit'],birak:[1.4,'happy','selam','zipla'],firlat:[1.8,'excited','kanat','zipla'],
 kirp:[1.2,'wink','begen','merak'],gidik:[2.6,'laugh','sakla','titre'],kizgin:[3.2,'angry','bel','hayir'],
 salla:[3.6,'xeyes','bilmem','titre'],don:[7,'dizzy','kanat','sersem']};
HAREKETLER.push(['sersem','Sersemleme',(t,o)=>{o.z_+=.3*Math.sin(t*4.2);o.x+=.2*Math.sin(t*2.9);o.y+=.07*Math.sin(t*5);o.basYat+=.18*Math.sin(t*3.3+1);o.yaw+=.5*Math.sin(t*2.1)}]);

const simdi={yaw:0,basYaw:0};
let T=0,once=0,sonCizim=0,kirpS=0,sonKirp=1.5,bakX=0,bakY=0,hedefBak=[0,0],sonBak=1;
let ifade=null,ifadeBit=0,sonrakiIfade=3,jest=null,jestBit=0,sonrakiJest=7,tepkiBas=0;
const lerp=(a,b,k)=>a+(b-a)*k;
const bul=(l,id)=>l.some(x=>x[0]===id);

function durus(r,t,pozId,harId,yaw,dt){const o={x:0,y:0,z_:0,yaw:0,basYaw:0,basEg:0,basYat:0,eg:0,ez:0,takla:0,yuv:0,adim:0,teker:0,bakX:0,bakY:0};
 HAREKETLER.find(x=>x[0]===harId)[2](t,o);
 const g=r.govde;if(!g.ana)g.ana=g.t.slice();
 r.kok.t=[o.x,o.y+.12,0];r.kok.r=[0,yaw+o.yaw,0];
 g.r=[o.eg+o.takla+o.basEg,o.basYaw,o.z_+o.yuv+o.basYat];g.s=[1+o.ez*.7,1-o.ez,1+o.ez*.7];
 const hedef=POZLAR.find(x=>x[0]===pozId)[2](t),k=1-Math.exp(-dt*12);
 if(!r.el)r.el=r.kollar.map(()=>({h:[.22,-.9,.08],y:[.12,-1,.05]}));
 r.kollar.forEach((kl,i)=>{const c=r.el[i],h=Object.assign({},hedef[i]);h.h=h.h.slice();
  if(h.m!==undefined)h.h[0]=(h.m*kl.boy-Math.abs(kl.om[0]))/kl.boy;if(h.m!==undefined&&h.e===undefined)h.h[1]-=kl.indir;if(h.e!==undefined)h.h[1]=(kl.yuzY+h.e-kl.om[1])/kl.boy;
  c.h=V.kar(c.h,h.h,k);c.y=V.kar(c.y,h.y,k);kl.koy(c.h,c.y,h.b);kl.parcalar.forEach(p=>p.gizli=!S.eller)});
 return o}

/* ---------- kenar ışığı: robot.html ile aynı kurallar ---------- */
const RAIN=['#22d3ee','#3b82f6','#8b5cf6','#d946ef','#ec4899'],YESIL=['#22c58b','#6ee7b7','#10b981'];
const hex=h=>[1,3,5].map(i=>parseInt(h.slice(i,i+2),16));
const kar=(a,b,t)=>a.map((v,i)=>Math.round(v+(b[i]-v)*t));
const yazHex=c=>'#'+c.map(v=>v.toString(16).padStart(2,'0')).join('');
const yumusak=t=>t*t*(3-2*t);
function dalga(s,p){if(s==='sabit')return 1;if(s==='yanson')return p<.15?yumusak(p/.15):p<.55?1:p<.75?1-yumusak((p-.55)/.2):0;
 if(s==='kalp'){const v=(m,g)=>Math.max(0,1-Math.abs(p-m)/g);return yumusak(Math.max(v(.14,.13),v(.40,.15)*.85))}return(1-Math.cos(2*Math.PI*p))/2}
function halkaBul(t,dinle){
 if(!isik||isik.sekil==='orijinal'||(dinle&&!isik.dinle))return{halka:{renkler:dinle?RAIN:YESIL,hiz:dinle?3.3:.35,guc:dinle?1:.62+.38*(.5+.5*Math.sin(t*1.96))},goz:null,guc:dinle?1:.45};
 const l=isik.renkler.map(hex),n=l.length,f=t/isik.sure,i=Math.floor(f)%n,p=f%1,s=isik.sekil;let c=l[i];
 if(s==='sabit'||s==='donen')c=kar(c,l[(i+1)%n],yumusak(p));else if(p>.85)c=kar(c,l[(i+1)%n],yumusak((p-.85)/.15));
 const k=isik.alt+(isik.ust-isik.alt)*dalga(s,p),d=s==='donen'&&n>1,ac=kar(c,[255,255,255],.45);
 return{halka:{renkler:d?isik.renkler:[yazHex(c),yazHex(ac),yazHex(c)],hiz:2*Math.PI/(isik.sure*1.4),guc:k},goz:isik.goz?yazHex(ac):null,guc:k}}

function neOynasin(){
 const dinle=S.durum==='active';
 /* öncelik: dokunma tepkisi, dinleme/konuşma, seçili ayarlar */
 if(tepki&&T<tepki.bit){const x=TEPKILER[tepki.ad];return{goz:x[1],poz:x[2],hareket:x[3]}}
 tepki=null;
 /* müzik dansı: dinleme ve konuşma bunu keser */
 if(S.dans==='ritim'&&!dinle&&!S.konusuyor){
  /* müzik modu 2: her vuruşta yeni poz, 4 vuruşta bir yeni hareket, 8 vuruşta bir dönüş */
  const rp=['boks','yumruk','sagagoster','solagoster','davul','dalga','kos','kanat','sevinc','zafer','beni','yukari','alkis','kalp','dans','selam','selamsol','ikiselam'].filter(x=>POZLAR.some(y=>y[0]===x));
  const n=S.vN|0,hm=['zipla','dansg','zipla','salin','zipla','evet'];
  const ps8=n%8===0&&n>0;
  return{goz:n%8===0?'star':n%2?'music':'happy',poz:rp[(n*5)%rp.length],hareket:ps8?'topac':hm[Math.floor(n/4)%hm.length]}}
 if(S.dans==='sov'&&!dinle&&!S.konusuyor){
  /* müzik modu: tüm hareket, poz ve gözler sırayla döner */
  const ps=POZLAR.map(x=>x[0]).filter(x=>x!=='oto'),hs=['zipla','dansg','salin','yuvarlan','topac','takla','gezinti','ucus','suzul','titre'],gs=['music','happy','star','heart','excited','wink','cool','laugh'];
  const n=Math.floor(T/2.2);
  /* rap: her 3. adımda baş sallayarak ritimli el-kol hareketleri */
  if(n%3===2){const rp=['boks','yumruk','sagagoster','solagoster','beni','davul','kalp','zafer','dur','yukari'].filter(x=>ps.includes(x));
   return{goz:'cool',poz:rp[(n*3)%rp.length],hareket:'evet'}}
  return{goz:gs[n%gs.length],poz:ps[(n*7)%ps.length],hareket:hs[n%hs.length]}}
 if(S.dans&&!dinle&&!S.konusuyor){const d=S.dans==='sov'?'hizli':S.dans;return{goz:'music',poz:'dans',hareket:d==='hizli'?'zipla':d==='orta'?'dansg':'salin'}}
 let goz=S.kip,poz=S.poz,hareket=S.hareket;
 if(S.kip==='rastgele'){
  if(ifade&&T>ifadeBit)ifade=null;
  if(!ifade&&T>sonrakiIfade&&!dinle){const a=Object.keys(SURE);ifade=a[Math.random()*a.length|0];ifadeBit=T+SURE[ifade];sonrakiIfade=ifadeBit+2.4+Math.random()*2.6}
  goz=ifade||'normal'}
 if(S.poz==='oto'){
  if(jest&&T>jestBit)jest=null;
  if(!jest&&T>sonrakiJest&&!dinle){jest=JESTLER[Math.random()*JESTLER.length|0];jestBit=T+2.8;sonrakiJest=jestBit+6+Math.random()*8}
  poz='dinlen';if(jest&&!dinle){if(bul(POZLAR,jest[0]))poz=jest[0];if(S.kip==='rastgele')goz=jest[1]}}
 if(dinle){if(S.kip==='rastgele')goz='normal';if(S.poz==='oto')poz=S.konusuyor?'dinlen':'kulak'}
 return{goz,poz,hareket}}

/* ---------- eller pencereden taşmasın ---------- */
const BIRIM=()=>trs([0,0,0],[0,0,0],[1,1,1]);
function ustMatris(d,aranan,M){if(d===aranan)return M;const m=mc(M,d.m||trs(d.t,d.r,d.s));
 for(const k of d.alt){const x=ustMatris(k,aranan,m);if(x)return x}return null}
/* Elin her noktası motorun kamerasıyla ekrana izdüşürülür; kenarı aşan kadar el içeri çekilir */
function sigdir(el,ust,uzak){
 const f=1/Math.tan(13*Math.PI/180),oran=tuval.width/tuval.height,fx=oran>=1?f/oran:f,fy=oran>=1?f:f*oran;
 const e=Math.atan2(.35,uzak),D=Math.hypot(.35,uzak),ce=Math.cos(e),se=Math.sin(e),SINIR=.95;
 let sol=0,sag=0,alt=0,usttasan=0;
 const gez=(d,M)=>{if(d.gizli)return;const m=mc(M,d.m||trs(d.t,d.r,d.s));
  if(d.geo){const P=d.geo.P;for(let i=0;i<P.length;i+=3){const x=P[i],y=P[i+1],z=P[i+2],
    wx=m[0]*x+m[4]*y+m[8]*z+m[12],wy=m[1]*x+m[5]*y+m[9]*z+m[13],wz=m[2]*x+m[6]*y+m[10]*z+m[14],
    vy=ce*wy-se*wz,uzaklik=D-(se*wy+ce*wz),yx=SINIR*uzaklik/fx,yy=SINIR*uzaklik/fy;
    sag=Math.max(sag,wx-yx);sol=Math.max(sol,-yx-wx);usttasan=Math.max(usttasan,vy-yy);alt=Math.max(alt,-yy-vy)}}
  for(const k of d.alt)gez(k,m)};
 gez(el,ust);
 const kx=sol-sag,ky=alt-usttasan;if(!kx&&!ky)return;
 /* ekrandaki kaydırmayı elin bağlı olduğu düğümün eksenlerine çevir */
 const w=[kx,ky*ce,-ky*se],a=ust[0],b=ust[4],c=ust[8],g=ust[1],h=ust[5],i=ust[9],j=ust[2],k=ust[6],l=ust[10];
 const A=h*l-i*k,B=i*j-g*l,C=g*k-h*j,det=a*A+b*B+c*C;if(Math.abs(det)<1e-6)return;
 const m=new Float32Array(el.m);
 m[12]+=(A*w[0]+(c*k-b*l)*w[1]+(b*i-c*h)*w[2])/det;
 m[13]+=(B*w[0]+(a*l-c*j)*w[1]+(c*g-a*i)*w[2])/det;
 m[14]+=(C*w[0]+(b*j-a*k)*w[1]+(a*h-b*g)*w[2])/det;
 el.m=m}

const UZAKLIK=8.8;
function ciz(dt){
 const w=Math.max(1,Math.round(innerWidth*Math.min(2,devicePixelRatio||1))),h=Math.max(1,Math.round(innerHeight*Math.min(2,devicePixelRatio||1)));
 if(tuval.width!==w||tuval.height!==h){tuval.width=w;tuval.height=h}
 const dinle=S.durum==='active',n=neOynasin();
 if(T>sonKirp){const f=T-sonKirp;kirpS=f<.16?Math.sin(f/.16*Math.PI):0;if(f>=.16)sonKirp=T+1.8+Math.random()*3}
 if(T>sonBak){hedefBak=Math.random()<.5?[0,0]:[Math.random()-.5,(Math.random()-.5)*.6];sonBak=T+1.2+Math.random()*2.4}
 bakX=lerp(bakX,hedefBak[0],.2);bakY=lerp(bakY,hedefBak[1],.2);
 if(T-surukleAn>.18)surukle*=Math.exp(-dt*6);
 let hedef=S.yon*Math.PI/180;if(S.donus==='oto')hedef+=Math.sin(T*.9)*1.05;
 /* dinlerken, yazı gösterirken ve tepki verirken yüz öne döner */
 if(dinle||yazi||tepki)hedef=0;
 hedef+=surukle*.8;
 if(S.donus==='tur'&&!dinle&&!yazi&&!tepki){simdi.yaw+=dt*1.5}else{let f=hedef-simdi.yaw;f=Math.atan2(Math.sin(f),Math.cos(f));simdi.yaw+=f*(1-Math.exp(-dt*6))}
 let fark=Math.atan2(Math.sin(hedef-simdi.yaw),Math.cos(hedef-simdi.yaw));if(S.donus==='tur'&&!dinle)fark=0;
 simdi.basYaw=lerp(simdi.basYaw,Math.max(-.55,Math.min(.55,fark*.7)),1-Math.exp(-dt*10));
 /* yazı okunurken gövde sade süzülür */
 const ht=tepki?T-tepkiBas:T*S.hiz/100;
 const o=durus(R,ht,n.poz,yazi?'suzul':n.hareket,simdi.yaw,dt);R.bas.r[1]+=simdi.basYaw*.4;
 if(S.eller)for(const kl of R.kollar){const ust=ustMatris(R.kok,kl.el,BIRIM());if(ust&&kl.el.m)sigdir(kl.el,ust,UZAKLIK)}
 const d=R.d,I=halkaBul(T,dinle),gr=I.goz||(n.goz==='normal'&&!dinle?d.idle:d.goz);
 yuzCiz(R.ek.c,{t:T,goz:n.goz,kirp:kirpS,bakX:o.bakX+bakX+simdi.basYaw*.8,bakY:o.bakY+bakY,renk:gr,zemin:d.zemin,kose:d.kose,pay:d.pay+.01,halka:I.halka,agiz:S.agiz,konusuyor:S.konusuyor&&!yazi,yazi:yazi,yaziSure:T-yaziBas,yaziBitti:()=>{yazi=''}});
 motor.yukle(R.ek.tex,R.ek.cv);
 const l=I.halka.renkler;motor.ciz(R.kok,renk(l[Math.floor(T*.7)%l.length]).map(v=>v*I.halka.guc*I.guc),UZAKLIK)}

function kare(z){requestAnimationFrame(kare);
 /* pil için saniyede en çok 30 kare */
 if(z-sonCizim<30)return;sonCizim=z;
 const dt=Math.min(.1,(z-once)/1000||0);once=z;T+=dt;ciz(dt)}

function renkUygula(){const d=MODELLER[0],h=S.renk==='beyaz'||!GOVDE_RENKLERI[S.renk]?d.renk:GOVDE_RENKLERI[S.renk];R.govdeMat.c=renk(h)}
window.robot=function(durum,renkAdi,kip){if(durum==='active')yazi='';S.durum=durum;S.renk=renkAdi;if(kip&&kip!==S.kip){S.kip=kip;ifade=null}if(R)renkUygula()};
window.robotIsik=function(a){isik=a};
window.robotKonus=function(v){S.konusuyor=!!v};
window.robotAyar=function(a){if(!a)return;
 if(a.poz==='oto'||bul(POZLAR,a.poz))S.poz=a.poz;if(bul(HAREKETLER,a.hareket))S.hareket=a.hareket;
 S.yon=+a.yon||0;S.donus=a.donus;if(bul(AGIZLAR,a.agiz))S.agiz=a.agiz;S.eller=a.eller!==false;S.hiz=Math.max(40,Math.min(180,+a.hiz||100))};
window.robotYazi=function(m){if(S.durum!=='idle'||tepki)return;yazi=String(m);yaziBas=T};
window.robotTepki=function(ad){const x=TEPKILER[ad];if(!x)return;
 /* süren baş dönmesini küçük tepkiler kesmez */
 if(tepki&&T<tepki.bit&&tepki.ad==='don'&&ad!=='don')return;
 yazi='';tepki={ad,bit:T+x[0]};tepkiBas=T};
window.robotDans=function(m){S.dans=/^(hizli|orta|yavas|sov|ritim)$/.test(m)?m:''};
window.robotVurus=function(n,g){S.vN=n|0;S.vG=+g||0};
window.robotSurukle=function(v){surukle=Math.max(-1,Math.min(1,+v||0));surukleAn=T};

window.robotHazir=false;
try{motor=new Motor(tuval);const d=MODELLER[0];R=d.kur(motor,d.renk);R.d=d;R.govdeMat=R.kollar[0].parcalar[0].mat;window.robotHazir=true;requestAnimationFrame(kare)}catch(e){console.error(e)}
