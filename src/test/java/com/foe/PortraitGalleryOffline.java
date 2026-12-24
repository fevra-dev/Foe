package com.foe;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Dev only (portrait framing plan, Task 2): redraws a ::foegallery run from the meshes it saved, with no client, so
 * the framing constants can be tuned over the whole corpus in seconds:
 * {@code ./gradlew galleryOffline --args="build/foe-gallery build/foe-gallery-offline"}. It reads the run's
 * index.tsv for the groups and meshes/ID.mesh for the models, and writes sheets and indexes as the run does.
 */
public final class PortraitGalleryOffline
{
	private PortraitGalleryOffline()
	{
	}

	public static void main(String[] args) throws IOException
	{
		if (args.length != 2)
		{
			System.err.println("usage: galleryOffline <run folder with index.tsv and meshes/> <output folder>");
			System.exit(2);
		}
		System.out.println(redraw(Paths.get(args[0]), Paths.get(args[1])));
	}

	/** Redraws every row of in/index.tsv from in/meshes into out, and returns the summary it printed. */
	static String redraw(Path in, Path out) throws IOException
	{
		List<String> rows = Files.readAllLines(in.resolve("index.tsv"), StandardCharsets.UTF_8);
		List<PortraitGallery.Entry> entries = new ArrayList<>();
		List<PortraitGallery.Missing> missing = new ArrayList<>();
		Map<Portrait.View, int[]> counts = new EnumMap<>(Portrait.View.class); // {drawn, clamped}
		for (String row : rows.subList(1, rows.size()))
		{
			String[] f = row.split("\t", -1);
			List<Integer> ids = new ArrayList<>();
			ids.add(Integer.parseInt(f[2]));
			for (String s : f[8].isEmpty() ? new String[0] : f[8].split(","))
			{
				ids.add(Integer.parseInt(s));
			}
			PortraitGallery.Group g = new PortraitGallery.Group("offline", ids, Arrays.asList(f[9].split(" \\| ")));
			Path file = PortraitMeshFile.meshPath(in, g.id);
			if (!Files.isRegularFile(file))
			{
				missing.add(new PortraitGallery.Missing(g, PortraitGallery.Why.NOT_LOADED));
				continue;
			}
			Portrait.Mesh mesh = PortraitMeshFile.read(file);
			PortraitGallery.Shape shape = PortraitGallery.parseDescribe(Portrait.describe(mesh));
			BufferedImage image = shape == null ? null : Portrait.render(mesh, PortraitGallery.RENDER);
			if (image == null)
			{
				missing.add(new PortraitGallery.Missing(g, PortraitGallery.Why.NOT_DRAWABLE));
				continue;
			}
			entries.add(new PortraitGallery.Entry(g, shape, image));
			int[] n = counts.computeIfAbsent(shape.view, v -> new int[2]);
			n[0]++;
			n[1] += clamped(mesh);
		}
		PortraitGalleryFiles.write(out, PortraitGallery.layout(entries), missing);
		StringBuilder s = new StringBuilder("galleryOffline: wrote ").append(out).append('\n');
		for (Map.Entry<Portrait.View, int[]> e : counts.entrySet())
		{
			s.append(e.getKey()).append(' ').append(e.getValue()[0]).append(" (clamped ").append(e.getValue()[1])
				.append(")\n");
		}
		return s.append("not drawn ").append(missing.size()).toString();
	}

	/** 1 when the head-and-shoulders square was cut to the whole body (spec revision G7). */
	private static int clamped(Portrait.Mesh mesh)
	{
		Portrait.Framing fr = Portrait.framing(mesh);
		return fr != null && fr.square.clamped ? 1 : 0;
	}
}
