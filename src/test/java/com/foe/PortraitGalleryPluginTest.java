package com.foe;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.TreeSet;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * What RuneLite checks about a plugin before it ever runs one line of it, run without a client. Each of these is a
 * way for the gallery to be silently absent: PluginManager.loadPlugins only logs and skips a class that fails the
 * first two, and EventBus.register throws for the third and the plugin does not start.
 */
public class PortraitGalleryPluginTest
{
	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void itIsAPluginRuneLiteWillLoad()
	{
		// PluginManager.loadPlugins: "has plugin descriptor, but is not a plugin" unless the direct superclass is Plugin
		assertEquals(Plugin.class, PortraitGalleryPlugin.class.getSuperclass());
		PluginDescriptor d = PortraitGalleryPlugin.class.getAnnotation(PluginDescriptor.class);
		assertNotNull("without a descriptor it is skipped", d);
		assertTrue(Modifier.isPublic(PortraitGalleryPlugin.class.getModifiers()));
	}

	/** Plan Task 2: the gallery saves each mesh where {@link PortraitGalleryOffline} looks for it. */
	@Test
	public void aSavedMeshLandsWhereTheOfflineToolReadsIt() throws Exception
	{
		Path run = tmp.newFolder("run").toPath();
		Portrait.Mesh mesh = new Portrait.Mesh(new float[3], new float[3], new float[3], new int[]{0}, new int[]{1},
			new int[]{2}, new int[]{1}, null, null, new byte[]{(byte) 200}, 1, false);
		PortraitGalleryPlugin.saveMesh(run, 12596, mesh);
		Path file = run.resolve("meshes").resolve("12596.mesh");
		assertTrue(file.toString(), Files.isRegularFile(file));
		assertArrayEquals(new byte[]{(byte) 200}, PortraitMeshFile.read(file).transparencies);
	}

	/** A mesh that cannot be written is logged, not thrown: the worker also draws and writes the sheets. */
	@Test
	public void aMeshThatCannotBeSavedDoesNotStopTheRun() throws Exception
	{
		Path run = tmp.newFolder("run").toPath();
		Files.write(run.resolve("meshes"), new byte[]{1}); // a file where the folder should be
		Portrait.Mesh mesh = new Portrait.Mesh(new float[3], new float[3], new float[3], new int[]{0}, new int[]{1},
			new int[]{2}, new int[]{1}, null, null, null, 1, false);
		PortraitGalleryPlugin.saveMesh(run, 7, mesh);
		assertTrue(Files.isRegularFile(run.resolve("meshes")));
	}

	@Test
	public void itIsADeveloperPluginSoOnlyTheDevLaunchersDeveloperModeLoadsIt()
	{
		PluginDescriptor d = PortraitGalleryPlugin.class.getAnnotation(PluginDescriptor.class);
		assertTrue(d.developerPlugin());
	}

	@Test
	public void itListensForTheChatCommandAndEverySubscriberIsNamedOnAndTheEventName()
	{
		TreeSet<String> events = new TreeSet<>();
		for (Method m : PortraitGalleryPlugin.class.getDeclaredMethods())
		{
			if (m.getAnnotation(Subscribe.class) == null)
			{
				continue;
			}
			assertEquals(m.toString(), 1, m.getParameterCount());
			String event = m.getParameterTypes()[0].getSimpleName();
			assertEquals("on" + event, m.getName());
			events.add(event);
		}
		assertEquals(Collections.singleton("CommandExecuted"), events);
	}
}
