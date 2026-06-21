package org.zeith.cmt;

import com.google.gson.*;
import net.minecraft.util.ResourceLocation;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class Config
{
	static final Map<ResourceLocation, AttackEntity> ENTITY_MAP = new HashMap<>();
	static final List<FactionEntry> FACTIONS = new ArrayList<>();

	static File dst;

	static void setup(File dstDir)
	{
		dst = dstDir;
		reload();
	}

	public static AttackEntity get(ResourceLocation id)
	{
		return ENTITY_MAP.get(id);
	}

	public static List<FactionEntry> getFactions()
	{
		return Collections.unmodifiableList(FACTIONS);
	}

	public static void reload()
	{
		if(dst == null) return;

		if(!dst.isDirectory())
		{
			if(dst.mkdirs()) __template();
			else return;
		}

		ENTITY_MAP.clear();
		FACTIONS.clear();

		for(File file : getAllJsons())
		{
			try(FileReader r = new FileReader(file))
			{
				JsonElement parsed = new JsonParser().parse(r);
				JsonObject root = parsed.getAsJsonObject();

				if(root.has("entity") && root.has("targets"))
				{
					AttackEntity ent = new AttackEntity(root);
					ENTITY_MAP.put(new ResourceLocation(ent.entity), ent);
				}

				if(root.has("faction"))
				{
					FACTIONS.add(new FactionEntry(root));
				}

			} catch(IOException e)
			{
				e.printStackTrace();
			}
		}

		File groupDir = new File(dst, "group_retaliation");
		if(groupDir.isDirectory())
		{
			File[] groupFiles = groupDir.listFiles(
					f -> !f.getName().startsWith("__") && f.getName().toLowerCase(Locale.ROOT).endsWith(".json")
			);
			if(groupFiles != null)
			{
				for(File file : groupFiles)
				{
					try(FileReader r = new FileReader(file))
					{
						JsonElement parsed = new JsonParser().parse(r);

						if(parsed.isJsonArray())
						{
							for(JsonElement el : parsed.getAsJsonArray())
								FACTIONS.add(new FactionEntry(el.getAsJsonObject()));
						}
						else if(parsed.isJsonObject())
						{
							FACTIONS.add(new FactionEntry(parsed.getAsJsonObject()));
						}

					} catch(IOException e)
					{
						e.printStackTrace();
					}
				}
			}
		}

		CustomMobTargets.LOG.info("[CMT] Loaded {} faction(s), {} entity target(s).", FACTIONS.size(), ENTITY_MAP.size());
	}

	static File[] getAllJsons()
	{
		return dst.listFiles(f -> !f.getName().startsWith("__") && f.getName().toLowerCase(Locale.ROOT).endsWith(".json"));
	}

	static void __template()
	{
		File file = new File(dst, "__creeper.json");
		try
		{
			Files.write(file.toPath(), ("{\n" +
					"  \"entity\": \"minecraft:creeper\",\n" +
					"  \"targets\": [\n" +
					"    {\n" +
					"\t  \"priority\": 2,\n" +
					"\t  \"check_sight\": true,\n" +
					"\t  \"entity\": \"minecraft:sheep\"\n" +
					"    }\n" +
					"  ]\n" +
					"}").getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE);
		} catch(IOException e) { e.printStackTrace(); }

		File groupDir = new File(dst, "group_retaliation");
		groupDir.mkdirs();

		File exampleFaction = new File(groupDir, "__example.json");
		try
		{
			Files.write(exampleFaction.toPath(), ("[\n" +
					"  {\n" +
					"    \"group_id\": \"piglin_family\",\n" +
					"    \"faction\": [\n" +
					"      \"minecraft:zombified_piglin\",\n" +
					"      \"minecraft:piglin\",\n" +
					"      \"minecraft:piglin_brute\"\n" +
					"    ],\n" +
					"    \"alert_range\": 64.0,\n" +
					"    \"anger_on_attack\": true,\n" +
					"    \"anger_on_hurt\": true,\n" +
					"    \"remember_attacker\": true,\n" +
					"    \"ignore_same_faction\": true\n" +
					"  }\n" +
					"]").getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE);
		} catch(IOException e) { e.printStackTrace(); }

		file = new File(dst, "__README.txt");
		try
		{
			Files.write(file.toPath(), ("=== CustomMobTargets Config README ===\n" +
					"\n" +
					"[Basic Feature] config/CustomMobTargets/*.json\n" +
					"  Adds AI attack targets so a mob will attack specific other mobs.\n" +
					"  Required keys: \"entity\" (attacker), \"targets\" (list of targets)\n" +
					"  Each target: \"priority\", \"check_sight\", \"entity\"\n" +
					"\n" +
					"[Group Retaliation] config/CustomMobTargets/group_retaliation/*.json\n" +
					"  When any faction member is attacked, all nearby members retaliate.\n" +
					"\n" +
					"  Key Reference:\n" +
					"    group_id           : Name of the faction (for logging, optional)\n" +
					"    faction            : List of mob types in the faction (mod:entity)\n" +
					"    alert_range        : Alert radius in blocks (default: 64)\n" +
					"    anger_on_attack    : true = react when an attack is attempted (before damage)\n" +
					"    anger_on_hurt      : true = react when damage is actually dealt\n" +
					"    remember_attacker  : true = set the attacker as the target for all faction members\n" +
					"    ignore_same_faction: true = no group retaliation if the attacker is in the same faction\n" +
					"                               (faction members fighting each other won't trigger a group response)\n" +
					"\n" +
					"Command: /cmt reload  (reload config)\n" +
					"Files starting with __ are ignored.").getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE);
		} catch(IOException e) { e.printStackTrace(); }
	}

	public static class AttackEntity
	{
		public final String entity;
		public final List<AttackTarget> targets;

		public AttackEntity(String entity, List<AttackTarget> targets)
		{
			this.entity = entity;
			this.targets = Collections.unmodifiableList(new ArrayList<>(targets));
		}

		public AttackEntity(JsonObject root)
		{
			this.entity = root.get("entity").getAsString();
			List<AttackTarget> targets = new ArrayList<>();
			JsonArray targetsJSON = root.getAsJsonArray("targets");
			for(JsonElement element : targetsJSON) targets.add(new AttackTarget(element.getAsJsonObject()));
			this.targets = Collections.unmodifiableList(targets);
		}
	}

	public static class AttackTarget
	{
		public final int priority;
		public final boolean check_sight;
		public final String entity;

		public AttackTarget(JsonObject root)
		{
			this.priority = root.get("priority").getAsInt();
			this.check_sight = root.get("check_sight").getAsBoolean();
			this.entity = root.get("entity").getAsString();
		}

		public AttackTarget(int priority, boolean check_sight, String entity)
		{
			this.priority = priority;
			this.check_sight = check_sight;
			this.entity = entity;
		}
	}

	public static class FactionEntry
	{
		public final String groupId;
		public final Set<ResourceLocation> members;
		public final double alertRange;
		public final boolean angerOnAttack;
		public final boolean angerOnHurt;
		public final boolean rememberAttacker;
		public final boolean ignoreSameFaction;

		public FactionEntry(JsonObject root)
		{
			this.groupId = root.has("group_id")
					? root.get("group_id").getAsString()
					: "unnamed_faction";

			Set<ResourceLocation> m = new HashSet<>();
			for(JsonElement el : root.getAsJsonArray("faction"))
				m.add(new ResourceLocation(el.getAsString()));
			this.members = Collections.unmodifiableSet(m);

			this.alertRange          = root.has("alert_range")          ? root.get("alert_range").getAsDouble()          : 64.0;
			this.angerOnAttack       = !root.has("anger_on_attack")     || root.get("anger_on_attack").getAsBoolean();
			this.angerOnHurt         = root.has("anger_on_hurt")        && root.get("anger_on_hurt").getAsBoolean();
			this.rememberAttacker    = !root.has("remember_attacker")   || root.get("remember_attacker").getAsBoolean();
			this.ignoreSameFaction   = root.has("ignore_same_faction")  && root.get("ignore_same_faction").getAsBoolean();
		}

		public boolean isMember(ResourceLocation type)
		{
			return type != null && members.contains(type);
		}
	}
}