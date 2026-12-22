package dev.emerald.funnel;

import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.*;

final class GundamMotionWeapons implements Listener {
    static final List<String> TYPES=List.of("hammer","destiny");
    private static final int LINKS=16, HAMMER_TICKS=32;
    private final JavaPlugin plugin;
    private final NamespacedKey kind, marker;
    private final EquipmentOffhand hammerShield;

    private static ItemStack shieldItem() {
        ItemStack shield = new ItemStack(Material.SHIELD);
        shield.editMeta(meta -> {
            meta.setItemModel(new NamespacedKey("funnel", "hyper_hammer_shield"));
            meta.displayName(Component.text("§cガンダムシールド"));
            meta.lore(List.of(Component.text("§b右クリック長押し: ガード")));
            meta.setUnbreakable(true);
        });
        return shield;
    }

    private void syncShield(Player p) {
        if (p.isDead() || p.getGameMode() == GameMode.SPECTATOR
                || !enabled("hammer") || !held(p).equals("hammer")) {
            hammerShield.recoverIfNeeded(p);
        } else if (p.getInventory().getItemInOffHand().getType().isAir()) {
            hammerShield.equip(p);
        }
    }
    private final Map<UUID,Motion> active=new HashMap<>();
    private final Map<UUID,Motion> idle=new HashMap<>();
    private final Map<UUID,Integer> sequences=new HashMap<>();
    private final Map<UUID,Map<String,Long>> cooldowns=new HashMap<>();
    private final Map<UUID,Long> input=new HashMap<>();
    private final Set<UUID> applying=new HashSet<>();
    private BukkitTask task;
    private static final class Motion {
        final String kind; final UUID world; final long start; final Vector direction;
        final List<ItemDisplay> parts=new ArrayList<>();
        final Set<UUID> hit=new HashSet<>();
        Location ball, previous, lastPlayer;
        Vector velocity=new Vector();
        boolean returning;
        int impactTick = -1, recallTick = -1;
        Vector lag = new Vector();
        int attackMode;
        Motion(String kind,Player p,long start){this.kind=kind;world=p.getWorld().getUID();this.start=start;direction=p.getEyeLocation().getDirection().normalize();}
    }
    GundamMotionWeapons(JavaPlugin plugin){this.plugin=plugin;
        hammerShield=new EquipmentOffhand(plugin,"hammer_offhand_backup","hammer_temporary_shield",shieldItem());
        kind=new NamespacedKey(plugin,"motion_weapon");marker=new NamespacedKey(plugin,"motion_display");}
    private String held(Player p){ItemStack item=p.getInventory().getItemInMainHand();if(!item.hasItemMeta())return "";String k=item.getItemMeta().getPersistentDataContainer().get(kind,PersistentDataType.STRING);return k!=null&&TYPES.contains(k)?k:"";}
    private ItemStack model(String id){ItemStack i=new ItemStack(Material.LEATHER_HORSE_ARMOR);ItemMeta m=i.getItemMeta();m.setItemModel(new NamespacedKey("funnel",id));m.setUnbreakable(true);i.setItemMeta(m);return i;}
    ItemStack giftItem(String k){
        if(!TYPES.contains(k))throw new IllegalArgumentException(k);
        ItemStack i=model(k.equals("hammer")?"hyper_hammer_handle":"destiny_controller");ItemMeta m=i.getItemMeta();
        m.displayName(Component.text(k.equals("hammer")?"§7ガンダム ハイパーハンマー":"§bデスティニーガンダム 光の翼"));
        if (k.equals("destiny")) m.lore(List.of(Component.text("§e右クリック: 光の翼を展開して高速突進")));
        m.getPersistentDataContainer().set(kind,PersistentDataType.STRING,k);
        if (k.equals("hammer")) m.lore(List.of(
                Component.text("§e左クリック: 回転投擲 → 横薙ぎ → 叩きつけ → 直線投擲"),
                Component.text("§b右クリック長押し: ガンダムシールドで防御"),
                Component.text("§7オフハンドが空のとき盾を自動装備")));
        var cd=m.getUseCooldown();cd.setCooldownSeconds(.05f);cd.setCooldownGroup(WeaponCooldowns.key(k));m.setUseCooldown(cd);
        i.setItemMeta(m);return i;
    }
    private int ticks(String k,String path,int fallback,int max){return Math.max(1,Math.min(max,plugin.getConfig().getInt("motion-weapons."+k+"."+path,fallback)));}
    private double number(String k,String path,double fallback,double max){double d=plugin.getConfig().getDouble("motion-weapons."+k+"."+path,fallback);return Double.isFinite(d)?Math.max(0,Math.min(max,d)):fallback;}
    private boolean enabled(String k){return plugin.getConfig().getBoolean("motion-weapons."+k+".enabled",true);}
    void start(){
        for(World w:(FunnelArmorPlugin.hotStart ? java.util.List.<org.bukkit.World>of() : Bukkit.getWorlds()))for(ItemDisplay d:w.getEntitiesByClass(ItemDisplay.class))if(d.getPersistentDataContainer().has(marker,PersistentDataType.BYTE))d.remove();
        Bukkit.getPluginManager().registerEvents(hammerShield,plugin);
        Bukkit.getPluginManager().registerEvents(this,plugin);task=Bukkit.getScheduler().runTaskTimer(plugin,this::tick,1,1);
    }
    void stop(){for(Player p:Bukkit.getOnlinePlayers())hammerShield.restore(p);if(task!=null)task.cancel();for(UUID id:new ArrayList<>(active.keySet()))clear(id);for(UUID id:new ArrayList<>(idle.keySet()))clearIdle(id);cooldowns.clear();input.clear();sequences.clear();}
    private void clearIdle(UUID id){Motion m=idle.remove(id);if(m!=null)for(ItemDisplay d:m.parts)if(d.isValid())d.remove();}
    private void clear(UUID id){Motion m=active.remove(id);if(m!=null)for(ItemDisplay d:m.parts)if(d.isValid())d.remove();}
    private ItemDisplay spawn(Player p,String id){return p.getWorld().spawn(p.getLocation(),ItemDisplay.class,d->{d.setItemStack(model(id));d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);d.setPersistent(false);d.setGravity(false);d.setInvulnerable(true);d.setTeleportDuration(1);d.setInterpolationDuration(1);d.getPersistentDataContainer().set(marker,PersistentDataType.BYTE,(byte)1);});}
    private static void pose(ItemDisplay d,Location at,Quaternionf rotation,float x,float y,float z){d.teleport(at);d.setTransformation(new Transformation(new Vector3f(),rotation,new Vector3f(x,y,z),new Quaternionf()));}
    private static Vector forward(Player p){double a=Math.toRadians(p.getLocation().getYaw());return new Vector(-Math.sin(a),0,Math.cos(a));}
    private static Vector right(Vector f){return new Vector(-f.getZ(),0,f.getX());}
    private static double handSide(Player p){return p.getMainHand()==org.bukkit.inventory.MainHand.RIGHT?1:-1;}
    // Anchor at the forward end of the held handle, not the torso or opposite arm.
    private static Location hammerAnchor(Player p){Vector f=forward(p);double side=handSide(p);return p.getLocation().add(0,p.isSneaking()?.88:1.02,0).add(right(f).multiply(side*.36)).add(f.multiply(.46));}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=false)
    public void interact(PlayerInteractEvent e){
        Player p=e.getPlayer();
        String k=held(p);
        if(k.isEmpty())return;
        boolean right=e.getAction()==Action.RIGHT_CLICK_AIR || e.getAction()==Action.RIGHT_CLICK_BLOCK;
        if (right && k.equals("hammer")) {
            if (hammerShield.equipped(p)) {
                e.setUseInteractedBlock(Event.Result.DENY);
                e.setUseItemInHand(e.getHand()==EquipmentSlot.OFF_HAND ? Event.Result.ALLOW : Event.Result.DENY);
            }
            return;
        }
        if(e.getHand()!=EquipmentSlot.HAND)return;
        boolean left=e.getAction()==Action.LEFT_CLICK_AIR || e.getAction()==Action.LEFT_CLICK_BLOCK;
        if (!(left && k.equals("hammer") || right && k.equals("destiny"))) return;
        e.setCancelled(true);
        activate(p,k);
    }

    private void activate(Player p,String k) {
        if(!enabled(k)||p.isDead()||p.getGameMode()==GameMode.SPECTATOR)return;
        UUID id=p.getUniqueId();long now=Bukkit.getCurrentTick();Long prev=input.put(id,now);if(prev!=null&&now-prev<=5)return;
        Motion current=active.get(id);
        if(current!=null&&!k.equals("hammer"))return;
        Map<String,Long> map=cooldowns.computeIfAbsent(id,key->new HashMap<>());
        long until=map.getOrDefault(k,0L);if(now<until){p.sendActionBar(Component.text("§c冷却中: "+((until-now+19)/20)+"秒"));return;}
        int cd=ticks(k,"cooldown-ticks",k.equals("hammer")?20:100,2400);
        if(!k.equals("hammer"))cd=Math.max(cd,ticks(k,"dash-ticks",12,30)+8);
        map.put(k,now+cd);WeaponCooldowns.show(p,k,cd);
        if(current!=null){active.remove(id);idle.put(id,current);}
        Motion m=new Motion(k,p,now);active.put(id,m);
        if(k.equals("hammer")){
            Motion resting=idle.remove(id);
            if(resting!=null&&resting.world.equals(m.world)&&resting.parts.stream().allMatch(ItemDisplay::isValid)){
                m.parts.addAll(resting.parts);m.ball=resting.ball.clone();
            }else{if(resting!=null)for(ItemDisplay d:resting.parts)d.remove();createHammer(p,m);}
            m.attackMode=(sequences.merge(id,1,Integer::sum)-1)&3;
        }else{
            m.lastPlayer=p.getLocation();
            for(int i=0;i<2;i++){m.parts.add(spawn(p,"destiny_wing_root"));for(int j=0;j<7;j++){ItemDisplay feather=spawn(p,j==0?"destiny_wing_outer":"destiny_wing_inner");feather.setBrightness(new Display.Brightness(15,15));m.parts.add(feather);}}
        }
        p.getWorld().playSound(p.getLocation(),Sound.BLOCK_BEACON_ACTIVATE,.8f,1.5f);
    }
    private boolean target(Entity e,Player p){return e instanceof LivingEntity l&&!l.isDead()&&e!=p&&!(e instanceof ArmorStand)&&(!(e instanceof Player q)||(q.getGameMode()!=GameMode.CREATIVE&&q.getGameMode()!=GameMode.SPECTATOR));}
    private void strike(Player p,Motion m,Location from,Location to,double radius){
        Vector d=to.toVector().subtract(from.toVector());double length=d.length();if(length<.001)return;d.normalize();
        RayTraceResult wall=p.getWorld().rayTraceBlocks(from,d,length,FluidCollisionMode.NEVER,true);if(wall!=null)length=from.toVector().distance(wall.getHitPosition());
        if(length<.001)return;
        RayTraceResult hit=p.getWorld().rayTraceEntities(from,d,length,radius,e->target(e,p)&&!m.hit.contains(e.getUniqueId()));
        if(hit!=null&&hit.getHitEntity() instanceof LivingEntity l&&m.hit.add(l.getUniqueId())){
            applying.add(p.getUniqueId());try{l.damage(DamageSettings.read(plugin.getConfig(),"motion-weapons."+m.kind+".damage",1.5),p);}finally{applying.remove(p.getUniqueId());}
            p.getWorld().spawnParticle(Particle.CRIT,l.getLocation().add(0,.8,0),8,.2,.2,.2,.08);
        }
    }
    private Location clip(Location from,Location to){Vector d=to.toVector().subtract(from.toVector());double len=d.length();if(len<.001)return to;d.normalize();RayTraceResult hit=from.getWorld().rayTraceBlocks(from,d,len,FluidCollisionMode.NEVER,true);return hit==null?to:hit.getHitPosition().toLocation(from.getWorld()).subtract(d.multiply(.08));}
    private void createHammer(Player p,Motion m){
        m.ball=restingBall(p);m.previous=m.ball.clone();
        m.parts.add(spawn(p,"hyper_hammer_ball"));
        for(int i=0;i<LINKS;i++)m.parts.add(spawn(p,"hyper_hammer_link"));
    }
    private Location restingBall(Player p){
        Location anchor=hammerAnchor(p);Vector f=forward(p),r=right(f);
        double side=handSide(p);
        return clip(anchor,anchor.clone().add(r.multiply(side*.13)).add(f.multiply(.20)).subtract(0,.60,0));
    }
    private void drawHammer(Player p,Motion m,int t,boolean moving){
        Location anchor=hammerAnchor(p),ball=m.ball;
        pose(m.parts.get(0),ball,new Quaternionf().rotateXYZ(moving?t*.24f:0,moving?t*.32f:0,0),.80f,.80f,.80f);
        Vector delta=ball.toVector().subtract(anchor.toVector());double sag=Math.min(.60,delta.length()*.09);
        Location prior=anchor;
        for(int i=0;i<LINKS;i++){
            double u=(i+1.0)/LINKS;
            Location end=anchor.clone().add(delta.clone().multiply(u)).subtract(0,Math.sin(Math.PI*u)*sag,0);
            if (moving) end.add(m.lag.clone().multiply(Math.sin(Math.PI*u)));
            end=clip(prior,end);Vector v=end.toVector().subtract(prior.toVector());
            Location mid=prior.clone().add(v.clone().multiply(.5));mid.setDirection(v.lengthSquared()>.00001?v:new Vector(0,0,1));
            float len=(float)Math.max(.001,v.length());
            float width=(float)Math.min(.52,Math.max(.06,len*2.2));
            pose(m.parts.get(i+1),mid,new Quaternionf().rotateZ((i%2)*(float)Math.PI/2),width,width,len/.25f);prior=end;
        }
    }
    private void idleHammer(Player p,long now){
        UUID id=p.getUniqueId();Motion m=idle.get(id);
        if(m!=null&&(!m.world.equals(p.getWorld().getUID())||m.parts.stream().anyMatch(d->!d.isValid()))){clearIdle(id);m=null;}
        if(m==null){m=new Motion("hammer",p,now);createHammer(p,m);idle.put(id,m);}
        Location goal=restingBall(p);if(m.ball.getWorld()!=goal.getWorld()||m.ball.distanceSquared(goal)>9)m.ball=goal;
        else m.ball=clip(hammerAnchor(p),m.ball.clone().add(goal.toVector().subtract(m.ball.toVector()).multiply(.55)));
        drawHammer(p,m,0,false);
    }
    // A physical contact is independent of the chain reaching full extension.
    private Location hammerContact(Motion m, Location from, Location goal, int tick) {
        Vector travel=goal.toVector().subtract(from.toVector());
        double length=travel.length();
        if(length<.001)return goal;
        travel.normalize();
        World world=from.getWorld();
        RayTraceResult hit=world.rayTraceBlocks(from,travel,length,FluidCollisionMode.NEVER,true);
        if(hit==null || hit.getHitBlock()==null)return goal;
        Vector normal=hit.getHitBlockFace()==null ? travel.clone().multiply(-1) : hit.getHitBlockFace().getDirection();
        Location point=hit.getHitPosition().toLocation(world).add(normal.clone().multiply(.09));
        if(m.impactTick<0){
            m.impactTick=tick;
            m.returning=true;
            var data=hit.getHitBlock().getBlockData();
            world.spawnParticle(Particle.BLOCK,point,46,.23,.21,.23,.32,data);
            world.spawnParticle(Particle.CLOUD,point,9,.15,.1,.15,.09);
            world.playSound(point,Sound.ENTITY_GENERIC_EXPLODE,.65f,.69f);
            world.playSound(point,data.getSoundGroup().getBreakSound(),1.45f,.67f);
            Vector a=normal.clone().crossProduct(Math.abs(normal.getY())>.9
                    ?new Vector(1,0,0):new Vector(0,1,0)).normalize();
            Vector b=normal.clone().crossProduct(a);
            for(int i=0;i<20;i++){
                double angle=i*Math.PI/10;
                Vector radial=a.clone().multiply(Math.cos(angle)).add(b.clone().multiply(Math.sin(angle)));
                Location rim=point.clone().add(radial.clone().multiply(.54));
                world.spawnParticle(Particle.BLOCK,rim,3,.09,.09,.09,.16,data);
                Vector spray=radial.multiply(.66).add(normal.clone().multiply(.45+(i%4)*.17));
                world.spawnParticle(Particle.CRIT,rim,0,spray.getX(),spray.getY(),spray.getZ(),.55);
            }
        }
        return point;
    }

    private boolean hammer(Player p,Motion m,int t){
        Location anchor=hammerAnchor(p),old=m.ball.clone();
        Vector f=forward(p),r=right(f);
        double max=Math.max(.1,number("hammer","range",7,128));
        boolean sweep=m.attackMode==1||m.attackMode==2;
        int launch=m.attackMode==3?4:7;
        boolean live=sweep?t>=4:t>=launch;
        if(!m.returning){
            Location goal;
            if(sweep){
                double phase=Math.min(1,t/14.0);
                double stroke=SwingTiming.sweep(phase);
                double span=Math.sin(Math.PI*phase);
                double reach=Math.min(max,.65+Math.max(0,max-.65)*span*(3.7/6.35));
                if(m.attackMode==1){
                    double yaw=handSide(p)*(1.78-3.56*stroke);
                    goal=anchor.clone().add(f.multiply(Math.cos(yaw)*reach))
                        .add(r.multiply(Math.sin(yaw)*reach)).add(0,.06+.41*span,0);
                }else{
                    double pitch=1.72-2.55*stroke;
                    goal=anchor.clone().add(f.multiply(Math.cos(pitch)*reach))
                        .add(r.multiply(handSide(p)*.55*(1-stroke))).add(0,Math.sin(pitch)*reach,0);
                }
                if(t==6)p.getWorld().playSound(anchor,Sound.ENTITY_PLAYER_ATTACK_SWEEP,1f,.65f);
                if(t>=14)m.returning=true;
            }else if(t<launch){
                double phase=t/(double)launch;
                double angle=handSide(p)*(Math.PI/2-5.9*phase*phase);
                double reach=.46+phase*.94;
                goal=m.attackMode==3
                    ?anchor.clone().subtract(f.multiply(.71*phase)).add(r.multiply(handSide(p)*.38)).add(0,.82*phase,0)
                    :anchor.clone().add(0,.94*phase,0).add(f.multiply(Math.cos(angle)*reach)).add(r.multiply(Math.sin(angle)*reach));
            }else{
                if(m.velocity.lengthSquared()<.00001){
                    m.velocity=m.direction.clone().multiply(m.attackMode==3?2.08:1.86);
                    p.getWorld().playSound(anchor,Sound.ENTITY_FIREWORK_ROCKET_BLAST,.9f,.7f);
                }
                goal=old.clone().add(m.velocity);
                m.velocity.multiply(.88).add(new Vector(0,-.079,0));
                if(t>=20)m.returning=true;
            }
            Vector offset=goal.toVector().subtract(anchor.toVector());
            if(offset.lengthSquared()>max*max){
                goal=anchor.clone().add(offset.normalize().multiply(max));
                if(!sweep && live)m.returning=true;
            }
            Location contact=live?hammerContact(m,old,goal,t):clip(old,goal);
            m.ball=clip(anchor,contact);
            if(live){
                strike(p,m,old,m.ball,sweep?number("hammer","sweep-hit-radius",.60,8):number("hammer","throw-hit-radius",.55,8));
                p.getWorld().spawnParticle(Particle.CRIT,m.ball,3,.09,.09,.09,.02);
            }
        }else{
            if(m.recallTick<0)m.recallTick=t;
            int age=t-m.recallTick;
            if(age>=(m.impactTick<0?0:2)){
                Location goal=restingBall(p);
                Vector d=goal.toVector().subtract(m.ball.toVector());
                double distance=d.length();
                if(distance<.18)return false;
                double speed=SwingTiming.recall(age-(m.impactTick<0?0:2),distance);
                m.ball=clip(m.ball,m.ball.clone().add(d.multiply(speed/distance)));
            }
        }
        m.lag.multiply(.44).add(old.toVector().subtract(m.ball.toVector()).multiply(.25));
        drawHammer(p,m,t,true);
        return t<HAMMER_TICKS;
    }
    private static final Particle.DustOptions BLUE=new Particle.DustOptions(Color.fromRGB(65,155,255),1.0f),PINK=new Particle.DustOptions(Color.fromRGB(240,105,255),.8f),WHITE=new Particle.DustOptions(Color.fromRGB(210,245,255),.6f);
    // Elevation from horizontal, longest feathers at the upper edge.
    private static final double[] FAN_ANGLE={70,54,38,22,6,-15,-38};
    private static final double[] FAN_LENGTH={2.65,2.95,2.85,2.55,2.30,1.95,1.65};
    private void wings(Player p,Motion m,int t,double open){
        Vector f=forward(p),r=right(f);
        Location base=p.getLocation().add(0,1.46,0).subtract(f.clone().multiply(.38));
        for(int i=0;i<2;i++){
            int side=i==0?-1:1;
            Location root=base.clone().add(r.clone().multiply(side*.24));
            root.setYaw(p.getLocation().getYaw());root.setPitch(0);
            pose(m.parts.get(i*8),root,new Quaternionf().rotateZ((float)(side*(.15+open*.40))),.48f,.62f,.48f);
            for(int j=0;j<7;j++){
                double angle=Math.toRadians(FAN_ANGLE[j]);
                double q=Math.max(.001,open);
                double length=FAN_LENGTH[j]*q;
                Vector direction=r.clone().multiply(side*Math.cos(angle)).add(new Vector(0,Math.sin(angle),0)).subtract(f.clone().multiply(.17+j*.025)).normalize();
                Location origin=root.clone().add(r.clone().multiply(side*.10)).add(0,.05-j*.045,0).subtract(f.clone().multiply(.12+j*.025));
                Location center=origin.clone().add(direction.clone().multiply(length*.5));
                // The feather mesh points along local +Y. Rotate it directly into the world-space fan direction.
                center.setYaw(0);center.setPitch(0);
                Quaternionf rotation=new Quaternionf().rotationTo(0,1,0,(float)direction.getX(),(float)direction.getY(),(float)direction.getZ());
                pose(m.parts.get(i*8+1+j),center,rotation,(float)(.82*q),(float)(length/1.5),(float)(.55*q));
            }
            for(int feather=0;feather<5;feather++)for(int step=1;step<=10;step++){double u=step/10.0;double span=(2.8-feather*.36)*open;Location point=root.clone().add(r.clone().multiply(side*span*u)).add(0,(.38+feather*.20)*u-.45*u*u,0).subtract(f.clone().multiply((.3+feather*.21)*u+1.1*u*u));p.getWorld().spawnParticle(Particle.DUST,point,1,0,0,0,0,feather%2==0?BLUE:PINK);if(step%3==0)p.getWorld().spawnParticle(Particle.DUST,point.clone().add(0,.035,0),1,0,0,0,0,WHITE);}
        }
    }
    private boolean destiny(Player p,Motion m,int t){
        int duration=ticks("destiny","dash-ticks",12,30);
        double open=Math.max(0,Math.min(1,Math.min((t+1)/4.0,(duration+8-t)/5.0)));
        wings(p,m,t,open);
        Location now=p.getLocation();if(m.lastPlayer!=null&&m.lastPlayer.getWorld()==now.getWorld()&&m.lastPlayer.distanceSquared(now)<16){
            if(t>3&&t<=duration+3)strike(p,m,m.lastPlayer.clone().add(0,.9,0),now.clone().add(0,.9,0),number("destiny","hit-radius",.85,8));
            if(t%2==0&&t>3){Location ghost=m.lastPlayer.clone();for(int j=0;j<6;j++){ghost.add(0,.25,0);p.getWorld().spawnParticle(Particle.DUST,ghost,2,.22,.03,.15,0,BLUE);}}
        }
        m.lastPlayer=now;
        if(t>=4&&t<duration+4){
            Vector d=p.getEyeLocation().getDirection().normalize();double speed=number("destiny","dash-speed",1.05,1.5);Vector v=d.multiply(speed);v.setY(Math.max(-.35,Math.min(.45,v.getY())));
            Location center=now.clone().add(0,.9,0);if(clip(center,center.clone().add(v)).distanceSquared(center)<v.lengthSquared()*.75){p.setVelocity(new Vector(0,0,0));return false;}
            p.setVelocity(v);p.setFallDistance(0);
            if(t==4)p.getWorld().playSound(now,Sound.ENTITY_FIREWORK_ROCKET_LAUNCH,1f,.65f);
        }
        if(t==duration+4)p.setVelocity(p.getVelocity().multiply(.35));
        return t<duration+8;
    }
    private void tick(){long now=Bukkit.getCurrentTick();cooldowns.values().forEach(m->m.values().removeIf(v->v<=now));cooldowns.values().removeIf(Map::isEmpty);input.values().removeIf(v->now-v>200);
        for(UUID id:new ArrayList<>(active.keySet())){Motion m=active.get(id);Player p=Bukkit.getPlayer(id);if(p==null||!p.isOnline()||p.isDead()||!p.getWorld().getUID().equals(m.world)||!held(p).equals(m.kind)||!enabled(m.kind)||m.parts.stream().anyMatch(d->!d.isValid())){clear(id);continue;}int t=(int)(now-m.start);if(!(m.kind.equals("hammer")?hammer(p,m,t):destiny(p,m,t))){
                if(m.kind.equals("hammer")){active.remove(id);idle.put(id,m);}else clear(id);
            }}
        for(UUID id:new ArrayList<>(idle.keySet())){Player p=Bukkit.getPlayer(id);if(p==null||!p.isOnline()||p.isDead()||!held(p).equals("hammer")||!enabled("hammer")||active.containsKey(id))clearIdle(id);}
        for(Player p:Bukkit.getOnlinePlayers())syncShield(p);
        for(Player p:Bukkit.getOnlinePlayers())if(!p.isDead()&&held(p).equals("hammer")&&enabled("hammer")&&!active.containsKey(p.getUniqueId()))idleHammer(p,now);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void attack(io.papermc.paper.event.player.PrePlayerAttackEntityEvent event) {
        Player p=event.getPlayer();
        if (!held(p).equals("hammer") || !enabled("hammer")) return;
        event.setCancelled(true);
        activate(p,"hammer");
    }

    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)public void melee(EntityDamageByEntityEvent e){if(e.getDamager() instanceof Player p&&!held(p).isEmpty()&&!applying.contains(p.getUniqueId()))e.setCancelled(true);}
    @EventHandler public void held(PlayerItemHeldEvent e){hammerShield.restore(e.getPlayer());clear(e.getPlayer().getUniqueId());clearIdle(e.getPlayer().getUniqueId());}
    @EventHandler public void quit(PlayerQuitEvent e){hammerShield.restore(e.getPlayer());clear(e.getPlayer().getUniqueId());clearIdle(e.getPlayer().getUniqueId());}
    @EventHandler public void death(PlayerDeathEvent e){hammerShield.onDeath(e);clear(e.getEntity().getUniqueId());clearIdle(e.getEntity().getUniqueId());}
    @EventHandler public void world(PlayerChangedWorldEvent e){clear(e.getPlayer().getUniqueId());clearIdle(e.getPlayer().getUniqueId());}
    boolean command(CommandSender sender,String[] args){if(sender instanceof Player p){String k=args[0].toLowerCase(Locale.ROOT);long remaining=Math.max(0,cooldowns.getOrDefault(p.getUniqueId(),Map.of()).getOrDefault(k,0L)-Bukkit.getCurrentTick());sender.sendMessage("§b"+k+" §7/ CT "+((remaining+19)/20)+"秒");}else sender.sendMessage("§7/funnel give all [player]");return true;}
}
