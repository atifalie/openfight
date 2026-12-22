precision highp float;
varying vec3 N,C,P,V;
varying float material,flare;
void main(){
 vec3 n=normalize(N),v=normalize(-V);
 if(dot(n,v)<0.)n=-n;
 vec3 light=normalize(vec3(-.55,.78,-.34));
 float facing=max(dot(n,v),0.);
 float rim=pow(1.-facing,3.);
 float d=max(dot(n,light),0.);
 float spec=pow(max(dot(normalize(light+v),n),0.),34.);
 vec3 q=fract(P*vec3(31.33,13.41,45.37));
 q+=dot(q,q.zxy+33.33);
 float grain=fract((q.x+q.y)*q.z);
 float fabric=step(1.5,material);
 vec3 color=C*(.36+.85*d+.14*n.y+.31*grain);
 color+=vec3(.76,.85,.96)*(.24*rim+.32*spec)*(1.-.82*fabric);
 color+=vec3(.13,.105,.073)*smoothstep(.972,1.,grain)*(1.-fabric);
 color+=vec3(1.,.43,.1)*flare*.54;
 if(material>2.5)color=C+flare*.45;
 gl_FragColor=vec4(color,1.);
}
