(function(){
  const teaser=document.querySelector('[data-studio-page]');
  if(teaser&&location.hash==='#studio'){
    location.replace(teaser.href);
    return;
  }
  const output=document.querySelector('[data-studio-download-count]');
  if(!output)return;
  const number=new Intl.NumberFormat(document.documentElement.lang||'ru');
  let visible=false,pending=false,last=0,retries=0;
  async function refresh(){
    if(!visible||document.hidden||pending||Date.now()-last<15000)return;
    pending=true;last=Date.now();
    try{
      const response=await fetch('/api/studio-download-count?read='+Date.now(),{cache:'no-store',headers:{accept:'application/json'}});
      const data=await response.json();
      if(!response.ok||!data.ok||!Number.isSafeInteger(data.count)||data.count<0)throw new Error('unavailable');
      output.textContent=number.format(data.count);retries=0;
    }catch(_){if(retries++<2){last=0;setTimeout(refresh,5000)}}finally{pending=false}
  }
  if('IntersectionObserver' in window){
    new IntersectionObserver(records=>{visible=records.some(r=>r.isIntersecting);if(visible)refresh()},{threshold:0.1}).observe(output);
  }else{visible=true;refresh()}
  document.addEventListener('visibilitychange',refresh);
  window.addEventListener('pageshow',refresh);
  setInterval(refresh,45000);
  const download=document.querySelector('.studio-download');
  download?.addEventListener('click',()=>{
    // Each actual click gets a fresh URL so legacy CDN entries cannot hide a download.
    const u=new URL(download.href);
    u.searchParams.set('count',Date.now().toString(36)+'-'+Math.random().toString(36).slice(2,12));
    download.href=u.toString();
    setTimeout(refresh,20000);
  });
})();
