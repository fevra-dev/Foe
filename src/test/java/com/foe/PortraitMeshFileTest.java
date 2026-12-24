package com.foe;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class PortraitMeshFileTest
{
	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void aMeshComesBackAsItWasWritten() throws Exception
	{
		Portrait.Mesh m = new Portrait.Mesh(new float[]{-50, 50.5f, 50}, new float[]{-100, -100, 0},
			new float[]{1, 2, 3}, new int[]{0}, new int[]{1}, new int[]{2}, new int[]{12345}, new int[]{-2},
			new short[]{7}, new byte[]{(byte) 200}, 1, true);
		Path file = tmp.newFile("m.mesh").toPath();
		PortraitMeshFile.write(file, m);
		Portrait.Mesh back = PortraitMeshFile.read(file);
		assertArrayEquals(m.x, back.x, 0f);
		assertArrayEquals(m.y, back.y, 0f);
		assertArrayEquals(m.z, back.z, 0f);
		assertArrayEquals(m.a, back.a);
		assertArrayEquals(m.b, back.b);
		assertArrayEquals(m.c, back.c);
		assertArrayEquals(m.colours1, back.colours1);
		assertArrayEquals(m.colours3, back.colours3);
		assertArrayEquals(m.textures, back.textures);
		assertArrayEquals(m.transparencies, back.transparencies);
		assertEquals(1, back.faces);
		assertTrue(back.head);
	}

	/**
	 * The magic number is what makes a file "refused, not misread": a valid mesh with its first byte changed is an
	 * error, not a mesh. (Whole of the rest is intact, so only the magic check can refuse it.)
	 */
	@Test
	public void aFileThatIsNotAMeshIsRefused() throws Exception
	{
		Portrait.Mesh m = new Portrait.Mesh(new float[3], new float[3], new float[3], new int[]{0}, new int[]{1},
			new int[]{2}, new int[]{1}, null, null, null, 1, false);
		Path file = tmp.newFile("x.mesh").toPath();
		PortraitMeshFile.write(file, m);
		byte[] bytes = Files.readAllBytes(file);
		bytes[0] ^= 1;
		Files.write(file, bytes);
		try
		{
			PortraitMeshFile.read(file);
			fail("read a mesh whose magic number was wrong");
		}
		catch (IOException e)
		{
			assertTrue(String.valueOf(e.getMessage()), String.valueOf(e.getMessage()).contains("not a Foe mesh file"));
		}
	}

	@Test
	public void absentArraysStayAbsent() throws Exception
	{
		Portrait.Mesh m = new Portrait.Mesh(new float[3], new float[3], new float[3], new int[]{0}, new int[]{1},
			new int[]{2}, new int[]{1}, null, null, null, 1, false);
		Path file = tmp.newFile("n.mesh").toPath();
		PortraitMeshFile.write(file, m);
		Portrait.Mesh back = PortraitMeshFile.read(file);
		assertNull(back.colours3);
		assertNull(back.textures);
		assertNull(back.transparencies);
	}
}
