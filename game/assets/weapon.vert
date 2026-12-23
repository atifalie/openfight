precision highp float;
attribute vec3 pos,normal,paint;
attribute vec2 flags;
uniform vec4 view; // aspect, aim, lean, time
uniform vec4 event; // seconds since shot, reload fraction, recoil multiplier, fire duration
uniform vec2 target;
uniform vec4 motion;
varying vec3 N,C,P,V,localN;
varying float material,flare;
mat2 turn(float a){float c=cos(a),s=sin(a);return mat2(c,s,-s,c);}
float ease(float a,float b,float t){float x=clamp((t-a)/(b-a),0.,1.);return x*x*x*(10.+x*(-15.+6.*x));}
void main(){
 float a=view.y,l=view.z,t=view.w,age=event.x,r=event.y,id=flags.x;
 float compact=1.-step(.1,abs(motion.z-1.));
 float pistol=step(2.5,motion.z);
 float heavy=step(1.5,motion.z)*(1.-pistol);
 float roll=ease(0.,.34,r)*(1.-ease(.65,1.,r));
 float sweep=sin(3.14159265*r);
 float settle=ease(.58,.66,r)*(1.-ease(.66,.76,r));
 float reach=ease(.015,.30,r)*(1.-ease(.65,.965,r));
 float drop=ease(.275-.04*compact+.033*heavy,.48,r)*(1.-ease(.48,.667,r));
 float flick=sin(6.2831853*r)*sweep;
 float bolt=sin(3.141593*clamp(age/.088,0.,1.));
 float charge=smoothstep(.72,.79,r)*(1.-smoothstep(.79,.88,r));
 float kick=event.z*(1.-exp(-age*135.))*exp(-age*24.)*1.62;
 float ads=a*(1.-ease(0.,.22,r)*(1.-ease(.8,1.,r)));
 vec3 q=pos,n=normal;
 vec3 mag=vec3(-2.8*drop+1.6*drop*sin(r*11.),-19.*drop+.36*settle,-3.*drop+1.8*drop*cos(r*10.));
 mag+=vec3(3.4*compact*drop-1.7*heavy*drop,-2.8*compact*drop,heavy*drop*3.);
 if(id==1.0){q+=mag;}
 if(id==2.0)q.z-=mix(6.8,3.95,pistol)*max(bolt,charge);
 if(id==3.0||id==4.0){
  float weight=id==3.?1.:clamp((pos.z-15.)/36.,0.,1.);
  if(pistol>.5)weight=id==3.?1.:smoothstep(12.,34.,pos.z);
  float arc=sin(reach*3.141593);
  float openHand=arc*smoothstep(-2.,2.,pos.x)*weight;
  q.x+=openHand*1.38;
  q.y-=openHand*1.26;
  if(pistol>.5)q+=weight*(mag+vec3(-1.3,-5.,-.5)*reach+vec3(-2.,-1.,1.)*arc);
  else q+=weight*(vec3(.1,-9.2+1.9*heavy-1.6*compact,-15.)*reach+mag+vec3(-4.,-3.1,1.)*arc);
 }
 if(id==6.0){
   if(age>.41){gl_Position=vec4(2.,2.,2.,1.);return;}
   q.xz=turn(age*35.)*q.xz;n.xz=turn(age*35.)*n.xz;
   q.xy=turn(age*17.)*q.xy;n.xy=turn(age*17.)*n.xy;
   q+=vec3(3.+age*75.,-6.+pistol*3.+age*70.-age*age*240.,31.+pistol*13.-age*25.);
 }
 if(id==8.0&&(age>.38||motion.w<.5)){gl_Position=vec4(2.,2.,2.,1.);return;}
 if(id==7.0&&age>event.w){gl_Position=vec4(2.,2.,2.,1.);return;}
 float free=(1.-ads);
 float damp=free*(1.-roll);
 float yaw=(-.211-.044*compact+.028*heavy)*free+(-.701+.155*compact-.061*heavy)*roll-.05*sweep+.008*kick*sin(t*37.)+.013*motion.x*damp;
 float pitch=(.124+.024*compact-.018*heavy)*free+.032*kick+.054*roll+.021*settle+.013*motion.y*damp+.03*heavy*flick;
 float bank=-.24*l+(.53-.18*compact+.17*heavy)*roll+.08*sweep+.018*kick+.032*motion.x*damp+.066*flick;
 if(pistol>.5){
  yaw=(-.305*free-.395*roll+.01*motion.x*damp);
  pitch=.195*free+.061*kick+.125*roll+.015*motion.y*damp;
  bank=-.28*l+.71*roll+.05*sweep+.035*kick+.04*motion.x*damp;
 }
 mat2 Y=turn(yaw),X=turn(pitch),Z=turn(bank);
 q.zy= X*q.zy;n.zy=X*n.zy;
 q.zx= Y*q.zx;n.zx=Y*n.zx;
 q+=vec3((18.7+sin(t*1.6)*.12)*free+10.4*roll,(-10.25+cos(t*1.83)*.13)*free+14.5*roll-.92*drop,-kick*1.22+roll*22.4-ads*10.-free*2.4);
 q+=pistol*vec3(2.7*free-6.*roll,-1.8*free-3.7*roll,6.*ads-19.*roll);
 q.x+=(-2.8*compact+2.5*heavy)*roll;
 q.y+=(-2.8*heavy+1.7*compact)*roll;
 q.xy=Z*q.xy;n.xy=Z*n.xy;
 q.x+=l*free*5.4;
 vec2 align=vec2(target.x,-target.y)*q.z*vec2(view.x,1.);
 q.xy+=align;
 localN=normal;
 if(id==7.0){q.xy+=normal.xy*(4.9+age*38.+heavy*1.8-compact*.4-pistol*1.3);q.z-=.12;}
 if(id==8.0){
   q.xy+=normal.xy*(2.7+age*19.)+vec2(sin(t*7.5)*age*5.,age*28.);
   q.z-=.15;
 }
 N=n;C=paint;P=pos;V=q;material=flags.y;
 flare=max(0.,1.-age/.061)*clamp((q.z-15.)/58.,0.,1.);
 if(id==8.0)flare=age;
 gl_Position=vec4(q.x*2./view.x,q.y*2.,q.z*1.012-1.81,q.z);
}
