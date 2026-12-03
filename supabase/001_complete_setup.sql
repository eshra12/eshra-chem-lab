-- ESHRA CHEM LAB | Run once in Supabase SQL Editor.
create extension if not exists pgcrypto;

create table if not exists public.profiles(id uuid primary key references auth.users(id) on delete cascade,email text,full_name text not null default '',role text not null default 'student' check(role in('student','teacher','owner')),created_at timestamptz not null default now());
create table if not exists public.subscription_plans(id uuid primary key default gen_random_uuid(),code text unique not null,name text not null,price_egp numeric(10,2) not null default 0 check(price_egp>=0),duration_days int not null default 30 check(duration_days>0),description text not null default '',features jsonb not null default '[]',experiment_limit int,is_active boolean not null default true,sort_order int not null default 0,created_at timestamptz not null default now());
create table if not exists public.subscriptions(id uuid primary key default gen_random_uuid(),user_id uuid not null references public.profiles(id) on delete cascade,plan_id uuid not null references public.subscription_plans(id),status text not null default 'pending' check(status in('pending','active','expired','cancelled')),starts_at timestamptz,ends_at timestamptz,payment_reference text,created_at timestamptz not null default now());
create index if not exists subscriptions_user_idx on public.subscriptions(user_id,status,ends_at desc);
create table if not exists public.chemicals(id uuid primary key default gen_random_uuid(),name_ar text not null,name_en text not null default '',formula text not null default '',atomic_number int,category text not null default 'general',properties jsonb not null default '{}',is_active boolean not null default true);
create table if not exists public.experiments(id uuid primary key default gen_random_uuid(),title text not null,description text not null default '',equation text not null default '',category text not null default 'عام',level text not null default 'مبتدئ',is_premium boolean not null default false,is_active boolean not null default true,sort_order int not null default 0,simulation jsonb not null default '{}',created_by uuid references public.profiles(id),created_at timestamptz not null default now());
create table if not exists public.experiment_reactions(id uuid primary key default gen_random_uuid(),experiment_id uuid not null references public.experiments(id) on delete cascade,step_order int not null default 1,label text not null default '',observation text not null default '',result_summary text not null default '',visual_state jsonb not null default '{}',is_active boolean not null default true);
create table if not exists public.experiment_history(id uuid primary key default gen_random_uuid(),user_id uuid not null references public.profiles(id) on delete cascade,experiment_id uuid not null references public.experiments(id),result_summary text not null default '',created_at timestamptz not null default now());
create index if not exists history_user_idx on public.experiment_history(user_id,created_at desc);
create table if not exists public.offers(id uuid primary key default gen_random_uuid(),title text not null,description text not null default '',discount_percent int not null default 0 check(discount_percent between 0 and 100),starts_at timestamptz,ends_at timestamptz,is_active boolean not null default true);
create table if not exists public.promo_codes(id uuid primary key default gen_random_uuid(),code text unique not null,discount_percent int not null default 0 check(discount_percent between 0 and 100),max_uses int,used_count int not null default 0,expires_at timestamptz,is_active boolean not null default true);
create table if not exists public.teacher_groups(id uuid primary key default gen_random_uuid(),teacher_id uuid not null references public.profiles(id) on delete cascade,name text not null,join_code text unique not null default upper(substr(encode(gen_random_bytes(6),'hex'),1,8)),created_at timestamptz not null default now());
create table if not exists public.teacher_group_members(group_id uuid not null references public.teacher_groups(id) on delete cascade,student_id uuid not null references public.profiles(id) on delete cascade,joined_at timestamptz not null default now(),primary key(group_id,student_id));
create table if not exists public.teacher_assignments(id uuid primary key default gen_random_uuid(),group_id uuid not null references public.teacher_groups(id) on delete cascade,experiment_id uuid not null references public.experiments(id),title text not null default '',due_at timestamptz,created_at timestamptz not null default now());

create or replace function public.is_owner() returns boolean language sql stable security definer set search_path=public as $$ select exists(select 1 from public.profiles where id=auth.uid() and role='owner'); $$;
create or replace function public.handle_new_user() returns trigger language plpgsql security definer set search_path=public as $$ begin insert into public.profiles(id,email,full_name,role) values(new.id,new.email,coalesce(new.raw_user_meta_data->>'full_name',''),'student') on conflict(id) do update set email=excluded.email; return new; end; $$;
drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created after insert on auth.users for each row execute procedure public.handle_new_user();

create or replace function public.current_plan_for(p_user uuid) returns table(plan_code text,experiment_limit int,plan_name text) language sql stable security definer set search_path=public as $$ select p.code,p.experiment_limit,p.name from public.subscriptions s join public.subscription_plans p on p.id=s.plan_id where s.user_id=p_user and s.status='active' and s.starts_at<=now() and s.ends_at>now() and p.is_active order by s.ends_at desc limit 1; $$;
create or replace function public.run_experiment(p_experiment_id uuid) returns jsonb language plpgsql security definer set search_path=public as $$
declare v_user uuid:=auth.uid(); v_exp public.experiments%rowtype; v_plan record; v_count int; v_start timestamptz;
begin
 if v_user is null then raise exception 'يجب تسجيل الدخول أولاً'; end if;
 perform 1 from public.profiles where id=v_user for update;
 select * into v_exp from public.experiments where id=p_experiment_id and is_active=true;
 if not found then raise exception 'التجربة غير متاحة'; end if;
 select * into v_plan from public.current_plan_for(v_user);
 if v_exp.is_premium and v_plan.plan_code is null then raise exception 'هذه التجربة متاحة للمشتركين فقط'; end if;
 if v_plan.plan_code is null or v_plan.plan_code='free' then
   select count(*) into v_count from public.experiment_history where user_id=v_user;
   if v_count>=2 then raise exception 'انتهت التجربتان المجانيتان. اختر باقة الطالب أو المعلم.'; end if;
 elsif v_plan.experiment_limit is not null then
   select starts_at into v_start from public.subscriptions where user_id=v_user and status='active' order by ends_at desc limit 1;
   select count(*) into v_count from public.experiment_history where user_id=v_user and created_at>=coalesce(v_start,now());
   if v_count>=v_plan.experiment_limit then raise exception 'وصلت إلى حد التجارب في باقتك.'; end if;
 end if;
 insert into public.experiment_history(user_id,experiment_id,result_summary) values(v_user,p_experiment_id,coalesce(v_exp.simulation->>'summary','تم تنفيذ المحاكاة التعليمية.'));
 return jsonb_build_object('summary',coalesce(v_exp.simulation->>'summary','تم تنفيذ المحاكاة التعليمية.'),'observation',coalesce(v_exp.simulation->>'observation','راجع التفسير العلمي.'),'visual_state',coalesce(v_exp.simulation->'visual_state','{}'::jsonb));
end; $$;
create or replace function public.join_teacher_group(p_code text) returns uuid language plpgsql security definer set search_path=public as $$ declare v_group uuid; begin if auth.uid() is null then raise exception 'يجب تسجيل الدخول'; end if; select id into v_group from public.teacher_groups where upper(join_code)=upper(trim(p_code)); if v_group is null then raise exception 'كود المجموعة غير صحيح'; end if; insert into public.teacher_group_members(group_id,student_id) values(v_group,auth.uid()) on conflict do nothing; return v_group; end; $$;

-- RLS on all application tables
alter table public.profiles enable row level security;
alter table public.subscription_plans enable row level security;
alter table public.subscriptions enable row level security;
alter table public.chemicals enable row level security;
alter table public.experiments enable row level security;
alter table public.experiment_reactions enable row level security;
alter table public.experiment_history enable row level security;
alter table public.offers enable row level security;
alter table public.promo_codes enable row level security;
alter table public.teacher_groups enable row level security;
alter table public.teacher_group_members enable row level security;
alter table public.teacher_assignments enable row level security;

-- Profile role cannot be changed by a normal user.
drop policy if exists profile_read on public.profiles;
create policy profile_read on public.profiles for select to authenticated using(id=auth.uid() or public.is_owner());
drop policy if exists profile_update_self on public.profiles;
create policy profile_update_self on public.profiles for update to authenticated using(id=auth.uid()) with check(id=auth.uid() and role='student');
drop policy if exists profile_owner on public.profiles;
create policy profile_owner on public.profiles for all to authenticated using(public.is_owner()) with check(public.is_owner());

-- Catalogue read by signed-in users, owner-only writes.
DO $$ DECLARE t text; BEGIN FOREACH t IN ARRAY ARRAY['subscription_plans','chemicals','experiments','experiment_reactions','offers'] LOOP
 EXECUTE format('drop policy if exists %I on public.%I',t||'_read',t);
 EXECUTE format('create policy %I on public.%I for select to authenticated using (is_active=true or public.is_owner())',t||'_read',t);
 EXECUTE format('drop policy if exists %I on public.%I',t||'_owner',t);
 EXECUTE format('create policy %I on public.%I for all to authenticated using(public.is_owner()) with check(public.is_owner())',t||'_owner',t);
END LOOP; END $$;
drop policy if exists subscriptions_read on public.subscriptions;
create policy subscriptions_read on public.subscriptions for select to authenticated using(user_id=auth.uid() or public.is_owner());
drop policy if exists subscriptions_owner on public.subscriptions;
create policy subscriptions_owner on public.subscriptions for all to authenticated using(public.is_owner()) with check(public.is_owner());
drop policy if exists history_read on public.experiment_history;
create policy history_read on public.experiment_history for select to authenticated using(user_id=auth.uid() or public.is_owner());
drop policy if exists groups_read on public.teacher_groups;
create policy groups_read on public.teacher_groups for select to authenticated using(teacher_id=auth.uid() or public.is_owner() or exists(select 1 from public.teacher_group_members m where m.group_id=id and m.student_id=auth.uid()));
drop policy if exists groups_teacher_manage on public.teacher_groups;
create policy groups_teacher_manage on public.teacher_groups for all to authenticated using((teacher_id=auth.uid() and exists(select 1 from public.profiles p where p.id=auth.uid() and p.role='teacher')) or public.is_owner()) with check((teacher_id=auth.uid() and exists(select 1 from public.profiles p where p.id=auth.uid() and p.role='teacher')) or public.is_owner());
drop policy if exists group_members_read on public.teacher_group_members;
create policy group_members_read on public.teacher_group_members for select to authenticated using(student_id=auth.uid() or exists(select 1 from public.teacher_groups g where g.id=group_id and g.teacher_id=auth.uid()) or public.is_owner());
drop policy if exists assignment_read on public.teacher_assignments;
create policy assignment_read on public.teacher_assignments for select to authenticated using(exists(select 1 from public.teacher_groups g where g.id=group_id and (g.teacher_id=auth.uid() or exists(select 1 from public.teacher_group_members m where m.group_id=g.id and m.student_id=auth.uid()))) or public.is_owner());
drop policy if exists assignment_teacher_manage on public.teacher_assignments;
create policy assignment_teacher_manage on public.teacher_assignments for all to authenticated using(exists(select 1 from public.teacher_groups g where g.id=group_id and g.teacher_id=auth.uid()) or public.is_owner()) with check(exists(select 1 from public.teacher_groups g where g.id=group_id and g.teacher_id=auth.uid()) or public.is_owner());
drop policy if exists promo_owner on public.promo_codes;
create policy promo_owner on public.promo_codes for all to authenticated using(public.is_owner()) with check(public.is_owner());

revoke all on function public.run_experiment(uuid) from public,anon;
grant execute on function public.run_experiment(uuid) to authenticated;
revoke all on function public.join_teacher_group(text) from public,anon;
grant execute on function public.join_teacher_group(text) to authenticated;
revoke all on function public.current_plan_for(uuid) from public,anon;
grant execute on function public.current_plan_for(uuid) to authenticated;

insert into public.subscription_plans(code,name,price_egp,duration_days,description,features,experiment_limit,sort_order) values
('free','مجاني',0,36500,'تجربتان افتراضيتان للتعرف على المعمل.','["تجربتان فقط","محتوى تعريفي محدود"]',2,1),
('student','طالب',25,30,'مكتبة موسعة وتجارب وسجل كامل.','["مكتبة التجارب","سجل التجارب","محتوى موسع"]',null,2),
('teacher','معلم',40,30,'كل مزايا الطالب مع أدوات المجموعات ومتابعة الطلاب.','["كل مزايا الطالب","مجموعات طلاب","إنشاء ومشاركة أنشطة","متابعة النتائج"]',null,3)
on conflict(code) do nothing;
insert into public.experiments(title,description,equation,category,level,is_premium,sort_order,simulation)
select v.* from (values
('التعادل الحمضي القاعدي','محاكاة رقمية لمفهوم التعادل وتكوّن ملح وماء.','HCl + NaOH → NaCl + H₂O','الأحماض والقواعد','مبتدئ',false,1,'{"summary":"يوضح النموذج تفاعل تعادل ينتج عنه ملح وماء.","observation":"يمثل تغيّر الدليل اللوني افتراضيًا قرب نقطة التعادل.","visual_state":{"color":"green"}}'::jsonb),
('تكوّن راسب','نموذج أيوني افتراضي لتكوّن مركب قليل الذوبان.','Ag⁺ + Cl⁻ → AgCl(s)','المحاليل','مبتدئ',false,2,'{"summary":"تتحد الأيونات لتكوين راسب كلوريد الفضة.","observation":"يظهر الراسب في النموذج كجسيمات فاتحة اللون.","visual_state":{"color":"white","precipitate":true}}'::jsonb),
('أكسدة الحديد','نموذج تعليمي مبسط لمفهوم الأكسدة.','Fe → Fe₂O₃ (نموذج مبسط)','الأكسدة والاختزال','متوسط',true,3,'{"summary":"يوضح النموذج انتقال الحديد إلى صورة مؤكسدة.","observation":"يتحول اللون الافتراضي تدريجيًا إلى بني محمر.","visual_state":{"color":"rust-brown"}}'::jsonb),
('الروابط الأيونية','استكشف انتقال الإلكترونات وتكوّن التجاذب الأيوني.','Na + Cl → Na⁺ + Cl⁻','الروابط الكيميائية','مبتدئ',true,4,'{"summary":"يمثل النموذج تكوّن أيون موجب وآخر سالب.","observation":"تتجاذب الشحنات المختلفة لتكوين مركب متعادل.","visual_state":{"ions":["Na+","Cl-"]}}'::jsonb)
) as v(title,description,equation,category,level,is_premium,sort_order,simulation)
where not exists(select 1 from public.experiments e where e.title=v.title);

-- After creating your own account in the app, promote it once from SQL Editor:
-- update public.profiles set role='owner' where email='YOUR_OWNER_EMAIL';
