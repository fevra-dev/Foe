package com.foe;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.Assert.assertTrue;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class PortraitGalleryOfflineTest
{
	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void aRunsMeshesAreRedrawnIntoSheets() throws Exception
	{
		Path in = tmp.newFolder("in").toPath();
		Path out = tmp.getRoot().toPath().resolve("out");
		Files.createDirectories(in.resolve("meshes"));
		// id 7 has its mesh (a chathead square); id 8's mesh was never saved
		PortraitMeshFile.write(in.resolve("meshes").resolve("7.mesh"), new Portrait.Mesh(
			new float[]{-50, 50, 50, -50}, new float[]{-100, -100, 0, 0}, new float[4],
			new int[]{0, 0}, new int[]{1, 2}, new int[]{2, 3}, new int[]{64, 64}, new int[]{-1, -1}, null, 2, true));
		Files.write(in.resolve("index.tsv"), (PortraitGallery.TSV_HEADER + "\n"
			+ "CHATHEAD-01\t1\t7\tGoblin\tCHATHEAD\t100\t100\t0\t9,10\tGoblin | Goblin chief\n"
			+ "UPRIGHT-01\t1\t8\tImp\tUPRIGHT\t95\t84\t66\t\tImp\n").getBytes(StandardCharsets.UTF_8));

		String summary = PortraitGalleryOffline.redraw(in, out);

		assertTrue(Files.isRegularFile(out.resolve("CHATHEAD-01.png")));
		String index = new String(Files.readAllBytes(out.resolve("index.tsv")), StandardCharsets.UTF_8);
		assertTrue(index, index.contains("\t7\tGoblin\tCHATHEAD\t") && index.contains("\t9,10\tGoblin | Goblin chief"));
		String missing = new String(Files.readAllBytes(out.resolve("unrendered.tsv")), StandardCharsets.UTF_8);
		assertTrue(missing, missing.contains("NOT_LOADED\t8\tImp"));
		assertTrue(summary, summary.contains("CHATHEAD 1 (clamped 0)") && summary.contains("not drawn 1"));
	}

	/** A saved mesh whose faces are all hidden has no portrait: it is listed as not drawable, not as missing. */
	@Test
	public void aMeshWithNothingToDrawIsListedAsNotDrawable() throws Exception
	{
		Path in = tmp.newFolder("in").toPath();
		Path out = tmp.getRoot().toPath().resolve("out");
		Files.createDirectories(in.resolve("meshes"));
		PortraitMeshFile.write(PortraitMeshFile.meshPath(in, 9), new Portrait.Mesh(
			new float[]{-50, 50, 50, -50}, new float[]{-100, -100, 0, 0}, new float[4],
			new int[]{0, 0}, new int[]{1, 2}, new int[]{2, 3}, new int[]{64, 64}, new int[]{-2, -2}, null, 2, true));
		Files.write(in.resolve("index.tsv"), (PortraitGallery.TSV_HEADER + "\n"
			+ "CHATHEAD-01\t1\t9\tGhost\tCHATHEAD\t100\t100\t0\t\tGhost\n").getBytes(StandardCharsets.UTF_8));

		String summary = PortraitGalleryOffline.redraw(in, out);

		String missing = new String(Files.readAllBytes(out.resolve("unrendered.tsv")), StandardCharsets.UTF_8);
		assertTrue(missing, missing.contains("NOT_DRAWABLE\t9\tGhost"));
		assertTrue(summary, summary.contains("not drawn 1"));
	}
}
