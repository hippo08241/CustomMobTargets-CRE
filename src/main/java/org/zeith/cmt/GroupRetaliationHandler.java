package org.zeith.cmt;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.List;

public class GroupRetaliationHandler
{
	@SubscribeEvent(priority = EventPriority.LOW)
	public void onLivingAttack(LivingAttackEvent event)
	{
		if(event.getEntityLiving().world.isRemote) return;

		EntityLivingBase attacker = extractAttacker(event.getSource());
		if(attacker == null) return;

		ResourceLocation victimType = getType(event.getEntityLiving());
		if(victimType == null) return;

		for(Config.FactionEntry faction : Config.getFactions())
		{
			if(!faction.angerOnAttack) continue;
			if(!faction.isMember(victimType)) continue;

			if(faction.ignoreSameFaction && faction.isMember(getType(attacker))) continue;

			alertFaction(event.getEntityLiving(), attacker, faction);
		}
	}
	@SubscribeEvent(priority = EventPriority.LOW)
	public void onLivingHurt(LivingHurtEvent event)
	{
		if(event.getEntityLiving().world.isRemote) return;

		EntityLivingBase attacker = extractAttacker(event.getSource());
		if(attacker == null) return;

		ResourceLocation victimType = getType(event.getEntityLiving());
		if(victimType == null) return;

		for(Config.FactionEntry faction : Config.getFactions())
		{
			if(!faction.angerOnHurt) continue;
			if(!faction.isMember(victimType)) continue;

			if(faction.ignoreSameFaction && faction.isMember(getType(attacker))) continue;

			alertFaction(event.getEntityLiving(), attacker, faction);
		}
	}

	private void alertFaction(EntityLivingBase victim, EntityLivingBase attacker, Config.FactionEntry faction)
	{
		double r = faction.alertRange;

		List<EntityLiving> nearby = victim.world.getEntitiesWithinAABB(
				EntityLiving.class,
				victim.getEntityBoundingBox().grow(r, r / 2.0, r)
		);

		for(EntityLiving mob : nearby)
		{
			if(mob == attacker) continue;

			ResourceLocation mobType = getType(mob);
			if(!faction.isMember(mobType)) continue;
			if(mob.getAttackTarget() == attacker) continue;

			if(faction.rememberAttacker)
				mob.setAttackTarget(attacker);

			if(mob instanceof EntityMob)
				((EntityMob) mob).setRevengeTarget(attacker);
		}
	}

	private EntityLivingBase extractAttacker(DamageSource source)
	{
		if(source.getTrueSource() instanceof EntityLivingBase)
			return (EntityLivingBase) source.getTrueSource();
		if(source.getImmediateSource() instanceof EntityLivingBase)
			return (EntityLivingBase) source.getImmediateSource();
		return null;
	}

	private ResourceLocation getType(EntityLivingBase entity)
	{
		if(entity == null) return null;
		for(EntityEntry entry : ForgeRegistries.ENTITIES)
		{
			if(entry.getEntityClass() == entity.getClass())
				return entry.getRegistryName();
		}
		return null;
	}
}