import { createRoot } from 'react-dom/client';
import ReaderApp from './components/ReaderApp';
import { native,isAndroid } from './lib/client';
import './app.css';
document.addEventListener('click',event=>{const target=(event.target as Element).closest('a');if(target?.href.startsWith('https://')&&isAndroid()){event.preventDefault();void native('open',{url:target.href});}});
createRoot(document.getElementById('root')!).render(<ReaderApp/>);
