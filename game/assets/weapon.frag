precision highp float;
varying vec3 N,C,P,V,localN;
varying float material,flare;
uniform sampler2D atlas;
void main(){
 if(material>7.5){
   vec2 p=localN.xy;
   float fog=texture2D(atlas,.27+p*.126+vec2(.02,flare*.16)).r;
   float alpha=(1.-smoothstep(.02,.98,length(p)))*(1.-smoothstep(.015,.38,flare))*(.08+fog*.48);
   gl_FragColor=vec4(vec3(.76,.77,.75)*alpha,alpha);return;
 }
 if(material>6.5){
  vec2 f=localN.xy;
  float r=length(f);
  float haze=1.-smoothstep(.04,1.,r);
  float core=1.-smoothstep(.04,.46,r);
  float a=clamp(flare*(1.42*core+.46*haze*haze),0.,1.);
  gl_FragColor=vec4(mix(vec3(1.,.42,.055),vec3(1.,.97,.78),core)*a,a);return;
 }
 if(material>5.5){
   vec2 uv=P.xy/vec2(2.79,2.09);
   float border=smoothstep(.7,1.,max(abs(uv.x),abs(uv.y)));
   float angle=1.-abs(dot(normalize(N),normalize(V)));
   float sky=smoothstep(-.9,.76,uv.y+.25*uv.x+2.*angle);
   float alpha=.06+.16*border+.14*sky+angle*.35;
   vec3 reflection=mix(vec3(.045,.14,.18),vec3(.25,.45,.58),sky);
   gl_FragColor=vec4(reflection*alpha,alpha);return;
 }
 if(material>2.5&&material<3.5){gl_FragColor=vec4(C,1.);return;}
 vec3 n=normalize(N),v=normalize(-V);
 if(dot(n,v)<0.)n=-n;
 vec3 light=normalize(vec3(-.51,.83,-.29));
 vec3 weight=abs(localN);weight*=weight;weight*=weight;weight/=max(.001,weight.x+weight.y+weight.z);
 bool leather=material>1.5&&material<2.5;
 bool textile=material>3.5;
 bool wrap=material>4.5;
 vec2 tile=vec2(leather||wrap?.5:0.,textile?.5:0.);
 vec3 uv=P/(leather?11.:textile?15.:13.);
#ifdef ECONOMY
 vec2 plane=weight.x>weight.y&&weight.x>weight.z?uv.zy:(weight.y>weight.z?uv.xz:uv.xy);
 vec3 tex=texture2D(atlas,tile+.009+.482*fract(plane)).rgb;
#else
 vec3 tex=texture2D(atlas,tile+.009+.482*fract(uv.zy)).rgb*weight.x
         +texture2D(atlas,tile+.009+.482*fract(uv.xz)).rgb*weight.y
         +texture2D(atlas,tile+.009+.482*fract(uv.xy)).rgb*weight.z;
#endif
 float val=dot(tex,vec3(.3,.59,.11));
 float rim=pow(clamp(1.-dot(n,v),0.,1.),3.);
 float d=max(dot(n,light),0.);
 float spec=pow(max(dot(normalize(light+v),n),0.),leather?14.:43.);
 vec3 color;
 if(textile||leather){
  vec3 base=leather?C*(.47+val*3.85):mix(C,tex,wrap?.72:.52);
  color=base*(.29+1.04*d+.17*n.y)+vec3(.69,.76,.87)*(.11*rim+spec*(leather?.14:.04));
 }else{
  float wear=smoothstep(.24,.49,val);
  vec3 base=C*(.35+val*2.37)+vec3(.29,.27,.24)*wear;
  color=base*(.34+.91*d+.17*n.y);
  color+=vec3(.73,.81,.91)*(.19*rim+.32*spec)*(.42+val*2.45);
  color+=vec3(.085,.096,.113)*smoothstep(.65,.99,reflect(-v,n).y);
 }
 float occlusion=1.-.26*exp(-abs(P.y+3.42)*2.)*(1.-smoothstep(3.5,5.,abs(P.z-28.5)));
 if(P.z>24.&&P.z<32.&&abs(P.x)<3.5&&P.y> -2.12){
  float edge=max(abs(P.x)/3.43,abs(P.y)/2.71);
  float bevel=1.-smoothstep(.015,.047,abs(P.z-26.));
  color+=vec3(.26,.24,.21)*bevel*smoothstep(.957,1.,edge)*(.5+val);
 }
 float contact=1.-.22*exp(-abs(P.x+3.2)*1.3)*exp(-abs(P.y+7.)*.5);
 color*=occlusion*contact;
 color+=vec3(.11,.077,.042)*max(0.,dot(n,normalize(vec3(.42,-.5,.35))))*rim;

 color+=vec3(1.,.43,.1)*flare*.32;
 gl_FragColor=vec4(color,1.);
}
