const {paint,N}=require('./holiday.cjs');
const active=process.argv[2]==='yes';
(async()=>{
 let frame=Buffer.allocUnsafe(N),off=0,n=0;
 for await(const chunk of process.stdin){
   let p=0;while(p<chunk.length){
     const count=Math.min(N-off,chunk.length-p);
     chunk.copy(frame,off,p,p+count);p+=count;off+=count;
     if(off===N){
       if(active)paint(frame,n);
       await new Promise((ok,err)=>process.stdout.write(frame,e=>e?err(e):ok()));n++;
       frame=Buffer.allocUnsafe(N);off=0;
     }
   }
 }
 if(off)throw Error('short frame');
 console.error('FRAMES',n);
})().catch(e=>{console.error(e);process.exit(1)});
