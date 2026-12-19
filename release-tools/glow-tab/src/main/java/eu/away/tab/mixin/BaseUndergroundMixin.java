package eu.away.tab.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import eu.away.tab.BaseCover;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Pseudo
@Mixin(targets = "eu.away.client.BaseFinder", remap = false)
abstract class BaseUndergroundMixin {
    @Unique private static final String GLOW_UNDERGROUND_CACHE = "# Glow Finder v6 | underground base evidence";

    @WrapOperation(method = "scan", at = @At(value = "INVOKE",
        target = "Leu/away/client/BaseFinder;evaluate(Lnet/minecraft/class_310;II[ILjava/util/List;Ljava/util/List;Ljava/util/List;)Lnet/minecraft/class_2338;",
        remap = false), require = 1, remap = false)
    private static BlockPos glow$filterEvidence(MinecraftClient client, int x, int z, int[] totals,
                                               List<?> evidence, List<?> spawners, List<?> zones,
                                               Operation<BlockPos> original) {
        var underground = new ArrayList<>();
        for (var entry : evidence) {
            BlockPos position = ((BaseEvidenceAccess) entry).glow$position();
            if (BaseCover.underground(client.world, position)) underground.add(entry);
        }
        return original.call(client, x, z, totals, underground, spawners, zones);
    }

    @ModifyConstant(method = "save",
        constant = @Constant(stringValue = "# Glow Finder v5 | combat material exclusions and separate geode markers"),
        require = 1, remap = false)
    private static String glow$newCacheHeader(String previous) {
        return GLOW_UNDERGROUND_CACHE;
    }

    @WrapOperation(method = "read", at = @At(value = "INVOKE",
        target = "Ljava/nio/file/Files;readAllLines(Ljava/nio/file/Path;Ljava/nio/charset/Charset;)Ljava/util/List;",
        remap = false), require = 1, remap = false)
    private static List<String> glow$discardUnverifiedBaseScores(Path path, Charset charset,
                                                                   Operation<List<String>> original) {
        List<String> rows = original.call(path, charset);
        if (!rows.isEmpty() && GLOW_UNDERGROUND_CACHE.equals(rows.getFirst())) return rows;
        List<String> clean = new ArrayList<>(rows.size());
        for (String row : rows) {
            String[] columns = row.split("\\t", -1);
            if (columns.length == 17 && !row.startsWith("#")) {
                String[] counts = columns[5].split(",", -1);
                if (counts.length == 37) {
                    Arrays.fill(counts, 22, 33, "0");
                    columns[5] = String.join(",", counts);
                    row = String.join("\t", columns);
                }
            }
            clean.add(row);
        }
        return clean;
    }
}
