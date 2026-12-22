precision highp float;
attribute vec3 pos,normal,paint;
attribute vec2 flags;
uniform vec4 view; // aspect, aim, lean, time
uniform vec4 event; // seconds since shot, reload fraction, recoil multiplier, fire duration
uniform vec2 target;
varying vec3 N,C,P,V;
varying float material,flare;
mat2 turn(float a){float c=cos(a),s=sin(a);return mat2(c,s,-s,c);}
void main(){
 float a=view.y,l=view.z,t=view.w,age=event.x,r=event.y,id=flags.x;
 float roll=smoothstep(.01,.26,r)*(1.-smoothstep(.71,.99,r));
 float reach=smoothstep(.04,.28,r)*(1.-smoothstep(.67,.89,r));
 float drop=smoothstep(.29,.47,r)*(1.-smoothstep(.49,.66,r));
 float bolt=sin(3.141593*clamp(age/.088,0.,1.));
 float charge=smoothstep(.72,.79,r)*(1.-smoothstep(.79,.88,r));
 float kick=event.z*(1.-exp(-age*135.))*exp(-age*24.)*1.62;
 float ads=a*(1.-roll);
 vec3 q=pos,n=normal;
 if(id==1.0){q+=vec3(-2.5*drop,-19.*drop,-3.*drop);}
 if(id==2.0)q.z-=6.8*max(bolt,charge);
 if(id==3.0||id==4.0){
  float weight=id==3.?1.:clamp((pos.z-15.)/36.,0.,1.);
  q+=weight*(vec3(.1,-9.2,-15.)*reach+vec3(-2.5,-19.,-3.)*drop);
 }
 if(id==6.0){
   if(age>.41){gl_Position=vec4(2.,2.,2.,1.);return;}
   q.xz=turn(age*35.)*q.xz;n.xz=turn(age*35.)*n.xz;
   q.xy=turn(age*17.)*q.xy;n.xy=turn(age*17.)*n.xy;
   q+=vec3(3.+age*75.,-6.+age*70.-age*age*240.,31.-age*25.);
 }
 if(id==7.0&&age>event.w){gl_Position=vec4(2.,2.,2.,1.);return;}
 float free=(1.-ads);
 float yaw=-.222*free-.74*roll+.008*kick*sin(t*37.);
 float pitch=.128*free+.049*kick+.054*roll;
 float bank=-.24*l+.61*roll+.018*kick;
 mat2 Y=turn(yaw),X=turn(pitch),Z=turn(bank);
 q.zy= X*q.zy;n.zy=X*n.zy;
 q.zx= Y*q.zx;n.zx=Y*n.zx;
 q+=vec3((19.6+sin(t*1.6)*.12)*free+9.5*roll,(-10.25+cos(t*1.83)*.13)*free+14.5*roll,-kick*1.22+roll*20.-ads*10.);
 q.xy=Z*q.xy;n.xy=Z*n.xy;
 q.x+=l*free*5.4;
 vec2 align=vec2(target.x,-target.y)*q.z*vec2(view.x,1.);
 q.xy+=align;
 N=n;C=paint;P=pos;V=q;material=flags.y;
 flare=max(0.,1.-age/.068)*clamp((q.z-15.)/58.,0.,1.);
 gl_Position=vec4(q.x*2./view.x,q.y*2.,q.z*1.012-1.81,q.z);
}
