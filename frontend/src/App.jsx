import { useEffect, useState } from 'react'
import { LayoutDashboard, CarFront, CalendarDays, Users, ShoppingBag, Wallet, LogOut, Menu, Plus, Search, ArrowRight, X, Trash2, Pencil, CheckCircle2, AlertCircle, ShieldCheck, ScrollText, Clock3, RefreshCw, ClipboardList } from 'lucide-react'
import { api, apiLogs, urlFoto, money, dateTime, perfilNome } from './api'

const staff = role => ['ADMIN', 'GERENTE', 'VENDEDOR'].includes(role)
const first = value => (value || '').split(' ')[0]
const statuses = { DISPONIVEL: 'Disponível', RESERVADO: 'Reservado', VENDIDO: 'Vendido', AGENDADO: 'Agendado', CANCELADO: 'Cancelado', CONCLUIDO: 'Concluído' }
const blankCar = { marca:'', modelo:'', anoFabricacao:2020, anoModelo:2020, cor:'', quilometragem:0, combustivel:'FLEX', cambio:'MANUAL', preco:'', descricao:'', status:'DISPONIVEL' }
const protegidas = ['testes', 'usuarios', 'vendas', 'financeiro', 'logs']
const paginaDoHash = () => { const id = window.location.hash.replace('#/', ''); return linkList.some(x => x.id === id) || id === 'login' ? id : 'inicio' }
const linkList = [
  { id:'inicio', name:'Visão geral', icon:LayoutDashboard },
  { id:'carros', name:'Veículos', icon:CarFront },
  { id:'testes', name:'Test-drives', icon:CalendarDays },
  { id:'usuarios', name:'Usuários', icon:Users, restricted:true },
  { id:'vendas', name:'Vendas', icon:ShoppingBag, restricted:true },
  { id:'financeiro', name:'Financeiro', icon:Wallet, admin:true },
  { id:'logs', name:'Logs de auditoria', icon:ScrollText, admin:true }
]
function Field({ label, children }) { return <label className="field"><span>{label}</span>{children}</label> }
function Dialog({ title, onClose, children }) { return <div className="overlay" onMouseDown={e=>{if(e.target===e.currentTarget) onClose()}}><div className="dialog"><div className="dialog-head"><h2>{title}</h2><button className="icon-button" onClick={onClose}><X size={20}/></button></div>{children}</div></div> }
function Empty({ text='Nenhum registro encontrado.' }) { return <div data-testid="vazio" className="empty"><ClipboardList size={35}/><p>{text}</p></div> }
function Status({ value }) { return <span className={'status status-'+(value||'').toLowerCase()}>{statuses[value] || value || '—'}</span> }
function Input({ value, onChange, ...props }) { return <input {...props} value={value ?? ''} onChange={e=>onChange(e.target.value)}/> }

export default function App() {
  const [token,setToken]=useState(sessionStorage.getItem('lojacarro_token')||'')
  const [user,setUser]=useState(null)
  const [page,setPage]=useState(paginaDoHash)
  const [destino,setDestino]=useState('inicio')
  const [carregandoUsuario,setCarregandoUsuario]=useState(!!sessionStorage.getItem('lojacarro_token'))
  const [cars,setCars]=useState([])
  const [tests,setTests]=useState([])
  const [users,setUsers]=useState([])
  const [sales,setSales]=useState([])
  const [finance,setFinance]=useState([])
  const [logs,setLogs]=useState([])
  const [logsErro,setLogsErro]=useState('')
  const [loading,setLoading]=useState(false)
  const [notice,setNotice]=useState(null)
  const [dialog,setDialog]=useState(null)
  const [sidebar,setSidebar]=useState(false)
  const [query,setQuery]=useState('')
  const [filter,setFilter]=useState('TODOS')

  const alert=(text,type='success')=>{setNotice({text,type});setTimeout(()=>setNotice(null),4500)}
  const irPara=id=>{window.location.hash='#/'+id}
  const logout=(mensagem)=>{sessionStorage.removeItem('lojacarro_token');setToken('');setUser(null);setCarregandoUsuario(false);setTests([]);setUsers([]);setSales([]);setFinance([]);setLogs([]);setLogsErro('');setDialog(null);setSidebar(false);irPara('inicio');if(typeof mensagem==='string')alert(mensagem,'error')}
  useEffect(()=>{const fn=()=>logout('Sua sessão expirou. Faça login novamente.');window.addEventListener('lojacarro:unauthorized',fn);return()=>window.removeEventListener('lojacarro:unauthorized',fn)},[])
  useEffect(()=>{const fn=()=>setPage(paginaDoHash());window.addEventListener('hashchange',fn);return()=>window.removeEventListener('hashchange',fn)},[])
  useEffect(()=>{
    if(carregandoUsuario)return
    if(!token&&protegidas.includes(page)){setDestino(page);setDialog({type:'login'});irPara('login');return}
    if(!token&&page==='login'&&!dialog)setDialog({type:'login'})
    if(user&&page==='login'){irPara('inicio');return}
    const link=linkList.find(x=>x.id===page)
    if(user&&link&&((link.restricted&&!staff(user.perfil))||(link.admin&&user.perfil!=='ADMIN'))){irPara('inicio');alert('Seu perfil não tem permissão para acessar esta página.','error')}
  },[page,token,user,carregandoUsuario])
  const refresh=async (identity=user)=>{
    setLoading(true)
    try {
      const role=identity?.perfil
      const requests=[api('/carros'),role ? api(staff(role)?'/test-drives':'/test-drives/meus') : Promise.resolve([]),staff(role)?api('/usuarios'):Promise.resolve([]),staff(role)?api('/vendas'):Promise.resolve([]),role==='ADMIN'?api('/contabilidade'):Promise.resolve([])]
      const values=await Promise.allSettled(requests)
      const setters=[setCars,setTests,setUsers,setSales,setFinance]
      values.forEach((x,i)=>{if(x.status==='fulfilled')setters[i](Array.isArray(x.value)?x.value:[])})
      const failed=values.filter(x=>x.status==='rejected')
      if(failed.length) alert(failed[0].reason.message,'error')
    } finally {setLoading(false)}
  }
  const carregarLogs=async()=>{
    setLogsErro('')
    try{const r=await apiLogs('/logs');setLogs(r?.content||[])}
    catch(e){setLogs([]);setLogsErro(e.message)}
  }
  useEffect(()=>{if(user?.perfil==='ADMIN'&&page==='logs')carregarLogs()},[page,user])
  useEffect(()=>{if(token){api('/auth/me').then(u=>{setUser(u);setCarregandoUsuario(false);refresh(u)}).catch(()=>logout('Sua sessão expirou. Faça login novamente.'))}else{api('/carros').then(setCars).catch(()=>{})}},[token])
  const run=async(fn, message='Operação realizada!')=>{
    try{await fn();setDialog(null);alert(message);await refresh()}catch(e){alert(e.message,'error')}
  }
  const navigate=id=>{irPara(id);setSidebar(false);setQuery('');setFilter('TODOS')}
  const shownLinks=linkList.filter(x=>(!x.restricted||staff(user?.perfil))&&(!x.admin||user?.perfil==='ADMIN')&&(user||!protegidas.includes(x.id)))
  const filteredCars=cars.filter(c=>(c.marca+' '+c.modelo+' '+c.anoModelo).toLowerCase().includes(query.toLowerCase())&&(filter==='TODOS'||c.status===filter))
  const title=linkList.find(x=>x.id===page)?.name||'LojaCarro'
  const paginaAtual=page==='login'?'inicio':page

  return <div className="app">
    <aside className={'sidebar '+(sidebar?'open':'')}>
      <div className="brand"><div className="brand-icon"><CarFront size={23}/></div><span>Loja<span className="brand-accent">Carro</span><small>GESTÃO DE VEÍCULOS</small></span></div>
      <div className="nav-label">MENU PRINCIPAL</div>
      <nav>{shownLinks.map(({id,name,icon:Icon})=><button key={id} data-testid={'nav-'+id} onClick={()=>navigate(id)} className={'nav-link '+(page===id?'active':'')}><Icon size={19}/><span>{name}</span></button>)}</nav>
      <div className="sidebar-bottom"><div className="support-card"><ShieldCheck size={18}/><div><strong>Área segura</strong><span>Gestão com acesso por perfil</span></div></div><div className="sidebar-foot">LojaCarro · Sistema acadêmico</div></div>
    </aside>
    {sidebar&&<div className="sidebar-shade" onClick={()=>setSidebar(false)}/>}
    <div className="main">
      <header className="topbar"><div className="top-left"><button className="mobile-menu icon-button" onClick={()=>setSidebar(!sidebar)}><Menu/></button><span className="breadcrumb">Painel</span><span className="sep">/</span><strong>{title}</strong></div><div className="top-right"><span className="today">{new Date().toLocaleDateString('pt-BR',{day:'2-digit',month:'long',year:'numeric'})}</span><div className="top-divider"/>{user?<><div className="avatar">{first(user.nome).charAt(0).toUpperCase()}</div><div className="user-meta"><strong data-testid="usuario-nome">{user.nome}</strong><span>{perfilNome[user.perfil]}</span></div><button data-testid="btn-sair" onClick={()=>logout()} className="icon-button logout" title="Sair"><LogOut size={18}/></button></>:<button data-testid="btn-entrar" className="btn btn-dark btn-small" onClick={()=>setDialog({type:'login'})}>Entrar <ArrowRight size={15}/></button>}</div></header>
      {notice&&<div data-testid="toast" data-tipo={notice.type} className={'toast '+notice.type}>{notice.type==='error'?<AlertCircle size={18}/>:<CheckCircle2 size={18}/>}<span>{notice.text}</span><button onClick={()=>setNotice(null)}><X size={15}/></button></div>}
      <div className="content">
        {paginaAtual==='inicio'&&<><div className="welcome"><div><div className="eyebrow">SUA LOJA, ORGANIZADA</div><h1>{user?'Olá, '+first(user.nome)+'!':'Bem-vindo à LojaCarro.'}</h1><p>{user?'Acompanhe os veículos, atendimentos e resultados da loja.':'Encontre seu próximo carro e agende uma visita de forma simples.'}</p><button onClick={()=>navigate('carros')} className="btn btn-light">Explorar veículos <ArrowRight size={17}/></button></div><div className="welcome-mark"><CarFront size={148} strokeWidth={0.8}/></div></div><div className="stat-grid"><Stat label="Veículos cadastrados" number={cars.length} icon={CarFront}/><Stat label="Disponíveis" number={cars.filter(c=>c.status==='DISPONIVEL').length} icon={CheckCircle2}/>{user&&<Stat label={staff(user.perfil)?'Test-drives agendados':'Meus agendamentos'} number={tests.filter(t=>t.status==='AGENDADO').length} icon={CalendarDays}/>}<Stat label={staff(user?.perfil)?'Vendas registradas':'Opções para você'} number={staff(user?.perfil)?sales.length:cars.filter(c=>c.status==='DISPONIVEL').length} icon={ShoppingBag}/></div><div className="section-title"><div><h2>Veículos em destaque</h2><p>Confira os modelos disponíveis</p></div><button className="text-button" onClick={()=>navigate('carros')}>Ver todos <ArrowRight size={16}/></button></div><div className="car-grid">{cars.filter(c=>c.status==='DISPONIVEL').slice(0,3).map(c=><CarCard key={c.id} car={c} onDetails={()=>setDialog({type:'car-info',data:c})} onTest={()=>user?setDialog({type:'test',data:c}):setDialog({type:'login'})}/>)}</div>{cars.length===0&&<Empty text="Nenhum veículo cadastrado ainda."/>}</>}
        {paginaAtual==='carros'&&<><Heading title="Veículos" subtitle="Gerencie o estoque e explore os modelos disponíveis." action={staff(user?.perfil)?<button data-testid="btn-novo-veiculo" className="btn btn-dark" onClick={()=>setDialog({type:'car',data:null})}><Plus size={18}/> Novo veículo</button>:null}/><div className="toolbar"><div className="search"><Search size={18}/><input data-testid="busca-veiculos" placeholder="Buscar marca, modelo ou ano..." value={query} onChange={e=>setQuery(e.target.value)}/></div><select data-testid="filtro-status" className="filter" value={filter} onChange={e=>setFilter(e.target.value)}><option value="TODOS">Todos os status</option><option value="DISPONIVEL">Disponíveis</option>{staff(user?.perfil)&&<><option value="RESERVADO">Reservados</option><option value="VENDIDO">Vendidos</option></>}</select><button className="icon-button refresh" title="Atualizar" onClick={()=>refresh()}><RefreshCw size={19}/></button></div><div className="car-grid">{filteredCars.map(c=><CarCard key={c.id} car={c} onDetails={()=>setDialog({type:'car-info',data:c})} onTest={()=>user?setDialog({type:'test',data:c}):setDialog({type:'login'})} onEdit={staff(user?.perfil)?()=>setDialog({type:'car',data:c}):null} onDelete={staff(user?.perfil)?()=>setDialog({type:'delete-car',data:c}):null}/>)}</div>{!filteredCars.length&&<Empty text="Nenhum veículo com esses filtros."/>}</>}
        {paginaAtual==='testes'&&user&&<><Heading title="Test-drives" subtitle={staff(user?.perfil)?'Agendamentos de clientes e visitas à loja.':'Consulte e acompanhe seus agendamentos.'} action={<button data-testid="btn-agendar-td" className="btn btn-dark" onClick={()=>setDialog({type:'test'})}><Plus size={18}/> Agendar test-drive</button>}/><div className="panel"><div className="panel-heading"><strong>{staff(user?.perfil)?'Todos os agendamentos':'Meus agendamentos'}</strong><span>{tests.length} registros</span></div><div className="table-wrap"><table data-testid="tabela-test-drives"><thead><tr><th>ID</th><th>Veículo</th>{staff(user?.perfil)&&<th>Cliente</th>}<th>Data e hora</th><th>Status</th><th>Ações</th></tr></thead><tbody>{tests.map(t=><tr data-testid="td-linha" data-status={t.status} key={t.id}><td>#{t.id}</td><td><strong>{t.carro||'Veículo #'+t.carroId}</strong></td>{staff(user?.perfil)&&<td>{t.clienteNome||'Cliente #'+t.clienteId}</td>}<td>{dateTime(t.dataHora)}</td><td><Status value={t.status}/></td><td>{t.status==='AGENDADO'&&<div className="actions"><button onClick={()=>run(()=>api('/test-drives/'+t.id+'/cancelar',{method:'PATCH'}),'Agendamento cancelado.')} data-testid="td-cancelar" className="link-danger">Cancelar</button>{staff(user?.perfil)&&<button onClick={()=>run(()=>api('/test-drives/'+t.id+'/status',{method:'PATCH',body:JSON.stringify({status:'CONCLUIDO'})}),'Test-drive concluído.')} data-testid="td-concluir" className="link-action">Concluir</button>}</div>}</td></tr>)}</tbody></table></div>{tests.length===0&&<Empty text="Nenhum agendamento encontrado."/>}</div></>}
        {paginaAtual==='usuarios'&&staff(user?.perfil)&&<><Heading title="Usuários" subtitle="Clientes e funcionários cadastrados na loja." action={<button className="btn btn-dark" onClick={()=>setDialog({type:'user'})}><Plus size={18}/> Novo usuário</button>}/><div className="panel"><div className="panel-heading"><strong>Contas cadastradas</strong><span>{users.length} usuários</span></div><div className="table-wrap"><table><thead><tr><th>Nome</th><th>E-mail</th><th>Perfil</th><th>Ações</th></tr></thead><tbody>{users.map(u=><tr key={u.id}><td><div className="person"><span className="person-icon">{first(u.nome).slice(0,1).toUpperCase()}</span><strong>{u.nome}</strong></div></td><td>{u.email}</td><td><span className="role-tag">{perfilNome[u.perfil]}</span></td><td><button className="link-action" onClick={()=>setDialog({type:'user',data:u})}>Editar</button></td></tr>)}</tbody></table></div>{users.length===0&&<Empty/>}</div></>}
        {paginaAtual==='vendas'&&staff(user?.perfil)&&<><Heading title="Vendas" subtitle="Registre e consulte as vendas realizadas." action={<button className="btn btn-dark" onClick={()=>setDialog({type:'sale'})}><Plus size={18}/> Nova venda</button>}/><div className="panel"><div className="panel-heading"><strong>Histórico de vendas</strong><span>{sales.length} vendas</span></div><div className="table-wrap"><table><thead><tr><th>ID</th><th>Veículo</th><th>Cliente</th><th>Valor</th><th>Ações</th></tr></thead><tbody>{sales.map(s=><tr key={s.id}><td>#{s.id}</td><td>{cars.find(c=>c.id===s.carroId)?.modelo||'#'+s.carroId}</td><td>{users.find(u=>u.id===s.usuarioId)?.nome||'#'+s.usuarioId}</td><td className="price-cell">{money(s.valor)}</td><td><button className="link-action" onClick={()=>setDialog({type:'sale',data:s})}>Editar</button></td></tr>)}</tbody></table></div>{!sales.length&&<Empty text="Nenhuma venda registrada."/>}</div></>}
        {paginaAtual==='financeiro'&&user?.perfil==='ADMIN'&&<><Heading title="Financeiro" subtitle="Entradas e saídas da loja." action={<button className="btn btn-dark" onClick={()=>setDialog({type:'finance'})}><Plus size={18}/> Nova movimentação</button>}/><div className="stat-grid finance-stats"><Stat label="Receitas" number={money(finance.filter(f=>f.tipo==='RECEITA').reduce((n,f)=>n+Number(f.valor),0))} icon={Wallet}/><Stat label="Despesas" number={money(finance.filter(f=>f.tipo==='DESPESA').reduce((n,f)=>n+Number(f.valor),0))} icon={Wallet}/></div><div className="panel"><div className="panel-heading"><strong>Movimentações</strong><span>{finance.length} registros</span></div><div className="table-wrap"><table><thead><tr><th>Descrição</th><th>Tipo</th><th>Valor</th><th>Ações</th></tr></thead><tbody>{finance.map(f=><tr key={f.id}><td>{f.descricao}</td><td><Status value={f.tipo}/></td><td className="price-cell">{money(f.valor)}</td><td><button onClick={()=>setDialog({type:'finance',data:f})} className="link-action">Editar</button></td></tr>)}</tbody></table></div>{!finance.length&&<Empty/>}</div></>}
        {paginaAtual==='logs'&&user?.perfil==='ADMIN'&&<><Heading title="Logs de auditoria" subtitle="Operações registradas pelo logs-api, que recebe as mensagens pelo RabbitMQ." action={<button data-testid="logs-atualizar" className="btn btn-dark" onClick={carregarLogs}><RefreshCw size={18}/> Atualizar</button>}/><div className="panel"><div className="panel-heading"><strong>Últimos registros</strong><span>{logs.length} registros</span></div>{logsErro&&<div data-testid="logs-erro" className="empty"><AlertCircle size={35}/><p>Não foi possível consultar os logs: {logsErro}</p></div>}<div className="table-wrap"><table data-testid="tabela-logs"><thead><tr><th>Horário</th><th>Usuário</th><th>Ação</th><th>Detalhes</th></tr></thead><tbody>{logs.map(l=><tr data-testid="log-linha" key={l.eventoId}><td>{dateTime(l.ocorridoEm)}</td><td>{l.usuario||'—'}</td><td><span className="role-tag">{l.acao}</span></td><td>{l.modulo} · {l.descricao}</td></tr>)}</tbody></table></div>{!logs.length&&!logsErro&&<Empty text="Nenhum log registrado ainda."/>}</div></>}
      </div>
    </div>
    {dialog?.type==='login'&&<AuthModal onClose={()=>{setDialog(null);if(page==='login')irPara('inicio')}} onLogin={async(email,senha)=>{const d=await api('/auth/login',{method:'POST',body:JSON.stringify({email,senha})});sessionStorage.setItem('lojacarro_token',d.token);setCarregandoUsuario(true);setToken(d.token);setDialog(null);irPara(protegidas.includes(destino)?destino:'inicio');alert('Login realizado!')}} onRegister={async data=>{await api('/auth/register',{method:'POST',body:JSON.stringify(data)});alert('Conta criada! Faça login.')}} />}
    {dialog?.type==='car'&&<CarModal data={dialog.data} onClose={()=>setDialog(null)} onSave={async(d,file)=>{
      try {
        const carro = await api(dialog.data?'/carros/'+dialog.data.id:'/carros',{
          method:dialog.data?'PUT':'POST',body:JSON.stringify(d)
        })
        if (file) {
          const dados = new FormData()
          dados.append('arquivo',file)
          try {
            await api('/carros/'+carro.id+'/foto',{method:'POST',body:dados})
          } catch (erro) {
            alert('Veículo salvo, mas a foto falhou: '+erro.message,'error')
            setDialog(null)
            await refresh()
            return
          }
        }
        setDialog(null)
        alert('Veículo salvo com sucesso!')
        await refresh()
      } catch(erro) { alert(erro.message,'error') }
    }}/>}
    {dialog?.type==='car-info'&&<Dialog title="Detalhes do veículo" onClose={()=>setDialog(null)}><div data-testid="detalhe-veiculo" className="detail-car"><div className="car-image large">{dialog.data.fotoUrl?<img src={urlFoto(dialog.data.fotoUrl)} alt={dialog.data.modelo}/>:<CarFront size={80}/>}</div><h2>{dialog.data.marca} {dialog.data.modelo}</h2><div className="detail-price">{money(dialog.data.preco)}</div><div className="detail-info"><span>Ano <b>{dialog.data.anoModelo||'—'}</b></span><span>Quilometragem <b>{Number(dialog.data.quilometragem||0).toLocaleString('pt-BR')} km</b></span><span>Câmbio <b>{dialog.data.cambio||'—'}</b></span><span>Combustível <b>{dialog.data.combustivel||'—'}</b></span><span>Cor <b>{dialog.data.cor||'—'}</b></span><span>Situação <Status value={dialog.data.status}/></span></div><p className="description">{dialog.data.descricao}</p><button data-testid="detalhe-agendar" className="btn btn-dark full" onClick={()=>setDialog({type:user?'test':'login',data:dialog.data})}>Agendar test-drive <ArrowRight size={17}/></button></div></Dialog>}
    {dialog?.type==='delete-car'&&<Dialog title="Excluir veículo" onClose={()=>setDialog(null)}><p>Deseja excluir <b>{dialog.data.marca} {dialog.data.modelo}</b> do catálogo?</p><div className="form-actions"><button className="btn btn-outline" onClick={()=>setDialog(null)}>Voltar</button><button data-testid="confirmar-exclusao" className="btn btn-danger" onClick={()=>run(()=>api('/carros/'+dialog.data.id,{method:'DELETE'}),'Veículo excluído.')}>Excluir</button></div></Dialog>}
    {dialog?.type==='user'&&<UserModal data={dialog.data} perfil={user?.perfil} onClose={()=>setDialog(null)} onSave={d=>run(()=>api(dialog.data?'/usuarios/'+dialog.data.id:'/usuarios',{method:dialog.data?'PUT':'POST',body:JSON.stringify(d)}),'Usuário salvo!')}/>}
    {dialog?.type==='test'&&<TestModal cars={cars} clients={users.filter(u=>u.perfil==='CLIENT')} user={user} car={dialog.data} onClose={()=>setDialog(null)} onSave={d=>run(()=>api('/test-drives',{method:'POST',body:JSON.stringify(d)}),'Test-drive agendado!')}/>}
    {dialog?.type==='sale'&&<SaleModal cars={cars} clients={users.filter(u=>u.perfil==='CLIENT')} data={dialog.data} onClose={()=>setDialog(null)} onSave={d=>run(()=>api(dialog.data?'/vendas/'+dialog.data.id:'/vendas',{method:dialog.data?'PUT':'POST',body:JSON.stringify(d)}),'Venda salva!')}/>}
    {dialog?.type==='finance'&&<FinanceModal data={dialog.data} onClose={()=>setDialog(null)} onSave={d=>run(()=>api(dialog.data?'/contabilidade/'+dialog.data.id:'/contabilidade',{method:dialog.data?'PUT':'POST',body:JSON.stringify(d)}),'Movimentação salva!')}/>}
  </div>
}
function Heading({title,subtitle,action}){return <div className="heading"><div><div className="eyebrow">GERENCIAMENTO</div><h1>{title}</h1><p>{subtitle}</p></div>{action}</div>}
function Stat({label,number,icon:Icon}){return <div className="stat"><div className="stat-icon"><Icon size={21}/></div><span>{label}</span><strong>{number}</strong></div>}
function CarCard({car,onDetails,onTest,onEdit,onDelete}){return <article data-testid="car-card" className="car-card"><div className="car-image">{car.fotoUrl?<img src={urlFoto(car.fotoUrl)} alt={car.modelo}/>:<div className="placeholder"><CarFront size={64} strokeWidth={1}/></div>}<Status value={car.status}/></div><div className="car-body"><div className="car-small">{car.anoModelo||'Ano não informado'} · {car.cambio||'Câmbio não informado'}</div><h3 data-testid="car-nome">{car.marca} {car.modelo}</h3><div className="car-desc">{Number(car.quilometragem||0).toLocaleString('pt-BR')} km <span>•</span> {car.combustivel||'—'}</div><div className="card-divider"/><div className="car-price">{money(car.preco)}</div><div className="card-buttons"><button data-testid="car-detalhes" className="btn btn-outline" onClick={onDetails}>Detalhes</button>{car.status==='DISPONIVEL'&&<button data-testid="car-agendar" className="btn btn-dark" onClick={onTest}>Agendar <ArrowRight size={15}/></button>}</div>{onEdit&&<div className="small-actions"><button data-testid="car-editar" onClick={onEdit}><Pencil size={14}/> Editar</button><button data-testid="car-excluir" onClick={onDelete}><Trash2 size={14}/> Excluir</button></div>}</div></article>}
function AuthModal({onClose,onLogin,onRegister}){const [mode,setMode]=useState('login');const [form,setForm]=useState({nome:'',email:'',senha:''});const [error,setError]=useState('');const [busy,setBusy]=useState(false);const submit=async e=>{e.preventDefault();setBusy(true);setError('');try{if(mode==='login')await onLogin(form.email,form.senha);else{await onRegister(form);setMode('login');setForm({...form,senha:''})}}catch(err){setError(err.message)}finally{setBusy(false)}};return <Dialog title={mode==='login'?'Entrar na conta':'Criar conta'} onClose={onClose}><p className="modal-intro">Acesse o painel da LojaCarro com seu e-mail e senha.</p><form onSubmit={submit} className="form">{mode==='register'&&<Field label="Nome completo"><Input data-testid="auth-nome" required value={form.nome} onChange={v=>setForm({...form,nome:v})} placeholder="Seu nome"/></Field>}<Field label="E-mail"><Input data-testid="auth-email" required type="email" value={form.email} onChange={v=>setForm({...form,email:v})} placeholder="voce@email.com"/></Field><Field label="Senha"><Input data-testid="auth-senha" required minLength={8} type="password" value={form.senha} onChange={v=>setForm({...form,senha:v})} placeholder="Pelo menos 8 caracteres"/></Field>{error&&<div data-testid="auth-erro" className="form-error">{error}</div>}<button data-testid="auth-enviar" disabled={busy} className="btn btn-dark full">{busy?'Aguarde...':mode==='login'?'Entrar':'Criar conta'} <ArrowRight size={17}/></button></form><div className="modal-switch">{mode==='login'?'Ainda não tem conta?':'Já tem uma conta?'} <button data-testid="auth-alternar" onClick={()=>{setMode(mode==='login'?'register':'login');setError('')}}>{mode==='login'?'Cadastre-se':'Fazer login'}</button></div></Dialog>}
function CarModal({data,onClose,onSave}){
  const [f,setF]=useState({...blankCar,...data})
  const [foto,setFoto]=useState(null)
  const [erroFoto,setErroFoto]=useState('')
  const [salvando,setSalvando]=useState(false)
  const set=(k,v)=>setF({...f,[k]:v})
  const escolherFoto=e=>{
    const arquivo=e.target.files?.[0]
    if (!arquivo) {setFoto(null);setErroFoto('');return}
    if (!['image/jpeg','image/png','image/webp'].includes(arquivo.type)) {
      setErroFoto('Escolha uma imagem JPG, PNG ou WebP.')
      setFoto(null)
      return
    }
    if (arquivo.size>5*1024*1024) {
      setErroFoto('A imagem deve ter no máximo 5 MB.')
      setFoto(null)
      return
    }
    setErroFoto('')
    setFoto(arquivo)
  }
  const submit=async e=>{
    e.preventDefault()
    if(erroFoto||salvando)return
    setSalvando(true)
    try {
      await onSave({
        ...f,
        anoFabricacao:Number(f.anoFabricacao),
        anoModelo:Number(f.anoModelo),
        quilometragem:Number(f.quilometragem),
        preco:Number(f.preco),
        fotoUrl:undefined,
        id:undefined
      },foto)
    } finally {setSalvando(false)}
  }
  return <Dialog title={data?'Editar veículo':'Cadastrar veículo'} onClose={onClose}>
    <form className="form" onSubmit={submit}>
      <div className="form-grid">
        {[['marca','Marca','text'],['modelo','Modelo','text'],['anoFabricacao','Ano de fabricação','number'],['anoModelo','Ano do modelo','number'],['cor','Cor','text'],['quilometragem','Quilometragem','number']].map(([key,label,type])=>
          <Field key={key} label={label}><Input data-testid={'car-'+key} required type={type} min={type==='number'?0:undefined} value={f[key]} onChange={v=>set(key,v)}/></Field>)}
        <Field label="Combustível"><select value={f.combustivel} onChange={e=>set('combustivel',e.target.value)}>{['FLEX','GASOLINA','ETANOL','DIESEL','ELETRICO','HIBRIDO'].map(v=><option key={v}>{v}</option>)}</select></Field>
        <Field label="Câmbio"><select value={f.cambio} onChange={e=>set('cambio',e.target.value)}>{['MANUAL','AUTOMATICO','AUTOMATIZADO','CVT'].map(v=><option key={v}>{v}</option>)}</select></Field>
        <Field label="Preço (R$)"><Input data-testid="car-preco" required type="number" min="0" step=".01" value={f.preco} onChange={v=>set('preco',v)}/></Field>
        <Field label="Situação"><select value={f.status} onChange={e=>set('status',e.target.value)}>{['DISPONIVEL','RESERVADO','VENDIDO'].map(v=><option key={v}>{v}</option>)}</select></Field>
      </div>
      <Field label="Descrição"><textarea rows="3" maxLength="1000" value={f.descricao||''} onChange={e=>set('descricao',e.target.value)}/></Field>
      <Field label={data?.fotoUrl?'Trocar foto do veículo':'Foto do veículo (opcional)'}>
        <input data-testid="car-foto" type="file" accept="image/jpeg,image/png,image/webp" onChange={escolherFoto}/>
      </Field>
      {foto&&<p className="photo-note">Foto selecionada: {foto.name}</p>}
      {erroFoto&&<div data-testid="car-erro-foto" className="form-error">{erroFoto}</div>}
      {data?.fotoUrl&&!foto&&<p className="photo-note">A foto atual será mantida se você não escolher outra.</p>}
      <div className="form-actions">
        <button className="btn btn-outline" type="button" onClick={onClose}>Cancelar</button>
        <button data-testid="car-salvar" className="btn btn-dark" disabled={salvando||!!erroFoto}>{salvando?'Salvando...':'Salvar veículo'}</button>
      </div>
    </form>
  </Dialog>
}
function UserModal({data,perfil,onClose,onSave}){const [f,setF]=useState({nome:data?.nome||'',email:data?.email||'',senha:'',perfil:data?.perfil||'CLIENT'});const options=perfil==='ADMIN'?['CLIENT','VENDEDOR','GERENTE','ADMIN']:perfil==='GERENTE'?['CLIENT','VENDEDOR']:['CLIENT'];const submit=e=>{e.preventDefault();onSave(f)};return <Dialog title={data?'Editar usuário':'Novo usuário'} onClose={onClose}><form className="form" onSubmit={submit}><Field label="Nome"><Input required value={f.nome} onChange={v=>setF({...f,nome:v})}/></Field><Field label="E-mail"><Input required type="email" value={f.email} onChange={v=>setF({...f,email:v})}/></Field><Field label={data?'Nova senha (opcional)':'Senha'}><Input required={!data} minLength={8} type="password" value={f.senha} onChange={v=>setF({...f,senha:v})}/></Field><Field label="Perfil"><select disabled={!!data&&perfil!=='ADMIN'} value={f.perfil} onChange={e=>setF({...f,perfil:e.target.value})}>{(data&&!options.includes(data.perfil)?[data.perfil]:options).map(v=><option key={v} value={v}>{perfilNome[v]}</option>)}</select></Field><div className="form-actions"><button type="button" className="btn btn-outline" onClick={onClose}>Cancelar</button><button className="btn btn-dark">Salvar</button></div></form></Dialog>}
function TestModal({cars,clients,user,car,onClose,onSave}){const [f,setF]=useState({carroId:car?.id||cars.find(c=>c.status==='DISPONIVEL')?.id||'',dataHora:'',clienteId:''});const isStaff=staff(user?.perfil);const submit=e=>{e.preventDefault();if(isStaff&&!f.clienteId)return;const d={carroId:Number(f.carroId),dataHora:f.dataHora+':00'};if(isStaff)d.clienteId=Number(f.clienteId);onSave(d)};return <Dialog title="Agendar test-drive" onClose={onClose}><p className="modal-intro">Escolha um veículo e um horário. Atendimento de segunda a sábado, das 9h às 18h.</p><form className="form" onSubmit={submit}><Field label="Veículo"><select data-testid="td-carro" required value={f.carroId} onChange={e=>setF({...f,carroId:e.target.value})}>{!f.carroId&&<option value="">Selecione</option>}{cars.filter(c=>c.status==='DISPONIVEL').map(c=><option key={c.id} value={c.id}>{c.marca} {c.modelo} · {c.anoModelo}</option>)}</select></Field>{isStaff&&<Field label="Cliente"><select data-testid="td-cliente" required value={f.clienteId} onChange={e=>setF({...f,clienteId:e.target.value})}><option value="">Selecione o cliente</option>{clients.map(c=><option value={c.id} key={c.id}>{c.nome} ({c.email})</option>)}</select></Field>}<Field label="Data e horário"><Input data-testid="td-data" required type="datetime-local" step="1800" value={f.dataHora} onChange={v=>setF({...f,dataHora:v})}/></Field><div className="info-box"><Clock3 size={18}/> Agendamentos duram 30 minutos, em horários cheios ou na meia hora.</div><div className="form-actions"><button type="button" className="btn btn-outline" onClick={onClose}>Cancelar</button><button data-testid="td-agendar" className="btn btn-dark">Agendar</button></div></form></Dialog>}
function SaleModal({cars,clients,data,onClose,onSave}){const [f,setF]=useState({carroId:data?.carroId||'',usuarioId:data?.usuarioId||'',valor:data?.valor||''});return <Dialog title={data?'Editar venda':'Registrar venda'} onClose={onClose}><form className="form" onSubmit={e=>{e.preventDefault();onSave({carroId:Number(f.carroId),usuarioId:Number(f.usuarioId),valor:Number(f.valor)})}}><Field label="Veículo"><select required value={f.carroId} onChange={e=>setF({...f,carroId:e.target.value})}><option value="">Selecione</option>{cars.map(c=><option value={c.id} key={c.id}>{c.marca} {c.modelo} — {money(c.preco)}</option>)}</select></Field><Field label="Cliente"><select required value={f.usuarioId} onChange={e=>setF({...f,usuarioId:e.target.value})}><option value="">Selecione</option>{clients.map(c=><option value={c.id} key={c.id}>{c.nome}</option>)}</select></Field><Field label="Valor (R$)"><Input required type="number" min=".01" step=".01" value={f.valor} onChange={v=>setF({...f,valor:v})}/></Field><div className="form-actions"><button className="btn btn-outline" type="button" onClick={onClose}>Cancelar</button><button className="btn btn-dark">Salvar venda</button></div></form></Dialog>}
function FinanceModal({data,onClose,onSave}){const [f,setF]=useState({tipo:data?.tipo||'RECEITA',descricao:data?.descricao||'',valor:data?.valor||''});return <Dialog title={data?'Editar movimentação':'Nova movimentação'} onClose={onClose}><form className="form" onSubmit={e=>{e.preventDefault();onSave({...f,valor:Number(f.valor)})}}><Field label="Tipo"><select value={f.tipo} onChange={e=>setF({...f,tipo:e.target.value})}><option value="RECEITA">Receita</option><option value="DESPESA">Despesa</option></select></Field><Field label="Descrição"><Input required maxLength={240} value={f.descricao} onChange={v=>setF({...f,descricao:v})}/></Field><Field label="Valor (R$)"><Input required type="number" min=".01" step=".01" value={f.valor} onChange={v=>setF({...f,valor:v})}/></Field><div className="form-actions"><button className="btn btn-outline" type="button" onClick={onClose}>Cancelar</button><button className="btn btn-dark">Salvar</button></div></form></Dialog>}
