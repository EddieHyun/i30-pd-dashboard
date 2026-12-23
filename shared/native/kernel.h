/* fx.c's two heavy loops, compiled plain (K(x) = x##_c) and, for a 32-bit ARM that has it, with NEON (kernel_neon.c). */
/* re + i im, m points already in bit-reversed order: two radix-2 stages a pass. tw: per pass w1, w2, w3 (cos and -sin rows of h) */
void K(fft)(int m,const float *tw,float *restrict re,float *restrict im){
    int h=1;
    if(__builtin_ctz(m)&1){for(int i=0;i<m;i+=2){float a=re[i],b=re[i+1];re[i]=a+b;re[i+1]=a-b;a=im[i];b=im[i+1];im[i]=a+b;im[i+1]=a-b;}h=2;}
    for(;h<m;h<<=2){
        const float *c1=tw,*s1=tw+h,*c2=tw+2*h,*s2=tw+3*h,*c3=tw+4*h,*s3=tw+5*h;tw+=6*h;
        for(int s=0;s<m;s+=4*h){
            float *restrict ar=re+s,*restrict ai=im+s,*restrict br=re+s+h,*restrict bi=im+s+h,*restrict cr=re+s+2*h,*restrict ci=im+s+2*h,*restrict dr=re+s+3*h,*restrict di=im+s+3*h;
#ifdef __ARM_NEON
#pragma clang loop vectorize(assume_safety)
#endif
            for(int k=0;k<h;k++){
                float xr=br[k]*c2[k]-bi[k]*s2[k],xi=bi[k]*c2[k]+br[k]*s2[k],yr=cr[k]*c1[k]-ci[k]*s1[k],yi=ci[k]*c1[k]+cr[k]*s1[k],zr=dr[k]*c3[k]-di[k]*s3[k],zi=di[k]*c3[k]+dr[k]*s3[k];
                float ur=ar[k]+xr,ui=ai[k]+xi,tr=ar[k]-xr,ti=ai[k]-xi,vr=yr+zr,vi=yi+zi,wr=yr-zr,wi=yi-zi;
                ar[k]=ur+vr;ai[k]=ui+vi;cr[k]=ur-vr;ci[k]=ui-vi;br[k]=tr+wi;bi[k]=ti-wr;dr[k]=tr-wi;di[k]=ti+wr;
            }
        }
    }
}
void K(mac)(float *restrict yr,float *restrict yi,const float *restrict xr,const float *restrict xi,const float *restrict hr,const float *restrict hi,int n){
    for(int k=0;k<n;k++){yr[k]+=xr[k]*hr[k]-xi[k]*hi[k];yi[k]+=xr[k]*hi[k]+xi[k]*hr[k];}
}
