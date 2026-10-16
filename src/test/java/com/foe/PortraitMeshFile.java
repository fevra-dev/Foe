package com.foe;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Dev only (portrait framing plan, Task 2): a {@link Portrait.Mesh} on disk, so a ::foegallery run's models can be
 * redrawn by {@link PortraitGalleryOffline} with no client. Each array is its length (-1 for null) then its values.
 */
final class PortraitMeshFile
{
	/** "FOE1": a file this does not recognise is refused, not misread. */
	private static final int MAGIC = 0x464F4531;

	private PortraitMeshFile()
	{
	}

	/**
	 * Where a run folder keeps the mesh of the shape whose lowest id is {@code id}: {@code meshes/ID.mesh}. The
	 * gallery plugin writes there and {@link PortraitGalleryOffline} reads there, so neither spells the path itself.
	 */
	static Path meshPath(Path runDir, int id)
	{
		return runDir.resolve("meshes").resolve(id + ".mesh");
	}

	static void write(Path file, Portrait.Mesh m) throws IOException
	{
		try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(file))))
		{
			out.writeInt(MAGIC);
			floats(out, m.x);
			floats(out, m.y);
			floats(out, m.z);
			ints(out, m.a);
			ints(out, m.b);
			ints(out, m.c);
			ints(out, m.colours1);
			ints(out, m.colours3);
			shorts(out, m.textures);
			bytes(out, m.transparencies);
			out.writeInt(m.faces);
			out.writeBoolean(m.head);
		}
	}

	static Portrait.Mesh read(Path file) throws IOException
	{
		try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file))))
		{
			if (in.readInt() != MAGIC)
			{
				throw new IOException("not a Foe mesh file: " + file);
			}
			float[] x = floats(in);
			float[] y = floats(in);
			float[] z = floats(in);
			int[] a = ints(in);
			int[] b = ints(in);
			int[] c = ints(in);
			int[] colours1 = ints(in);
			int[] colours3 = ints(in);
			short[] textures = shorts(in);
			byte[] transparencies = bytes(in);
			int faces = in.readInt();
			boolean head = in.readBoolean();
			return new Portrait.Mesh(x, y, z, a, b, c, colours1, colours3, textures, transparencies, faces, head);
		}
	}

	private static void floats(DataOutputStream out, float[] v) throws IOException
	{
		out.writeInt(v == null ? -1 : v.length);
		if (v != null)
		{
			for (float f : v)
			{
				out.writeFloat(f);
			}
		}
	}

	private static void ints(DataOutputStream out, int[] v) throws IOException
	{
		out.writeInt(v == null ? -1 : v.length);
		if (v != null)
		{
			for (int i : v)
			{
				out.writeInt(i);
			}
		}
	}

	private static void shorts(DataOutputStream out, short[] v) throws IOException
	{
		out.writeInt(v == null ? -1 : v.length);
		if (v != null)
		{
			for (short s : v)
			{
				out.writeShort(s);
			}
		}
	}

	private static void bytes(DataOutputStream out, byte[] v) throws IOException
	{
		out.writeInt(v == null ? -1 : v.length);
		if (v != null)
		{
			out.write(v);
		}
	}

	private static float[] floats(DataInputStream in) throws IOException
	{
		int n = in.readInt();
		if (n < 0)
		{
			return null;
		}
		float[] v = new float[n];
		for (int i = 0; i < n; i++)
		{
			v[i] = in.readFloat();
		}
		return v;
	}

	private static int[] ints(DataInputStream in) throws IOException
	{
		int n = in.readInt();
		if (n < 0)
		{
			return null;
		}
		int[] v = new int[n];
		for (int i = 0; i < n; i++)
		{
			v[i] = in.readInt();
		}
		return v;
	}

	private static short[] shorts(DataInputStream in) throws IOException
	{
		int n = in.readInt();
		if (n < 0)
		{
			return null;
		}
		short[] v = new short[n];
		for (int i = 0; i < n; i++)
		{
			v[i] = in.readShort();
		}
		return v;
	}

	private static byte[] bytes(DataInputStream in) throws IOException
	{
		int n = in.readInt();
		if (n < 0)
		{
			return null;
		}
		byte[] v = new byte[n];
		in.readFully(v);
		return v;
	}
}
