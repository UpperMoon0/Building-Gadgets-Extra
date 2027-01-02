"""Regression tests for release-only PacketWeave Gradle output collisions."""
import os
import pathlib
import subprocess
import sys
import tempfile
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]


class ReleaseBuildIsolationTests(unittest.TestCase):
    def test_nested_gradle_25_has_its_own_packetweave_output(self):
        nested_settings = (ROOT / "neoforge-26.1.2/settings.gradle").read_text(encoding="utf-8")
        api_build = (ROOT / "packetweave-api/build.gradle").read_text(encoding="utf-8")
        self.assertIn("project(':packetweave-api').projectDir=file('../packetweave-api')", nested_settings)
        self.assertIn("rootProject.name == 'building-gadgets-extra-neoforge-26.1.2'", api_build)
        self.assertIn("layout.buildDirectory = rootProject.layout.buildDirectory.dir('packetweave-api')", api_build)

    def test_release_aggregate_runs_do_not_parallelize_gradle_projects(self):
        release = (ROOT / "scripts/jenkins_verify.sh").read_text(encoding="utf-8")
        self.assertIn("flags=(--no-parallel --no-daemon --no-configuration-cache)", release)
        root = [line for line in release.splitlines() if line.startswith('./gradlew ')]
        self.assertEqual(len(root), 1)
        self.assertEqual(root[0].split()[1:-1], [
            ':common:build', ':packetweave-api:build', ':forge-1.16.5:build',
            ':forge-1.20.1:build', ':neoforge-1.21.1:build'])
        self.assertTrue(root[0].endswith('"${flags[@]}"'))
        independent = '(cd neoforge-26.1.2 && JAVA_HOME="$JAVA_HOME_25" ./gradlew test build "${flags[@]}")'
        self.assertEqual(release.count(independent), 1)
        self.assertLess(release.index(root[0]), release.index(independent))
        self.assertLess(release.index(independent), release.index('verify_copy_gui_mixin.py'))

    def test_pinned_builds_resolve_plugin_libraries_before_loader_proxies(self):
        from unittest.mock import patch
        import prepare_dependencies as deps

        script = ROOT / 'scripts/ci-libraries.gradle'
        for target in deps.TARGETS:
            with self.subTest(target=target), patch.object(deps.subprocess, 'run') as run:
                deps.run_gradle(ROOT / 'vendor/PacketWeave/targets' / target, ['build'], target, False)
                command = run.call_args.args[0]
                self.assertEqual(command[command.index('--init-script') + 1], str(script))
        for entry in ('jenkins_verify.sh', 'jenkins_client.sh'):
            shell = (ROOT / 'scripts' / entry).read_text(encoding='utf-8')
            self.assertIn('flags+=(--init-script ', shell)
            self.assertIn('/scripts/ci-libraries.gradle"', shell)
        aggregate = (ROOT / 'build.gradle').read_text(encoding='utf-8')
        self.assertIn('gradle.startParameter.initScripts.any', aggregate)
        self.assertIn("['--init-script', routing.absolutePath]", aggregate)
        init = script.read_text(encoding='utf-8')
        self.assertIn('centralLibraries(settings.pluginManagement.repositories)', init)
        self.assertLess(init.index("url = 'https://maven.minecraftforge.net/releases/'"),
                        init.index('centralLibraries(project.repositories)'))
        self.assertIn("project.projectDir.name.startsWith('forge-')", init)
        self.assertIn("excludeVersionByRegex 'net[.]minecraftforge', 'forge', '.*_mapped_.*'", init)

    @unittest.skipUnless(os.name == 'posix', 'Linux worker interpreter alias')
    def test_legacy_openui_python_is_private_and_cleaned_on_failure(self):
        from unittest.mock import patch
        import prepare_dependencies as deps

        with tempfile.TemporaryDirectory() as tmp, patch.object(deps, 'ROOT', pathlib.Path(tmp)):
            ui = deps.ROOT / 'vendor/OpenUI-MC/forge-1.16.5'
            ui.mkdir(parents=True)
            wrapper = ui / 'gradlew'
            wrapper.write_text('echo "$(command -v python)" > selected\n'
                               'python -c "import sys; print(sys.version_info.major)" > major || exit 2\n'
                               'exit 9\n')
            original = os.environ['PATH']
            with self.assertRaises(subprocess.CalledProcessError) as err:
                deps.run_gradle(ui, ['build'], 'forge-1.16.5', False)
            self.assertEqual(err.exception.returncode, 9)
            self.assertEqual((ui / 'major').read_text().strip(), str(sys.version_info.major))
            selected = pathlib.Path((ui / 'selected').read_text().strip())
            self.assertTrue(selected.parent.name.startswith('bge-python-'))
            self.assertFalse(selected.parent.exists())
            self.assertEqual(os.environ['PATH'], original)

    @unittest.skipUnless(os.name == 'posix', 'Jenkins runs on Linux')
    def test_forked_tool_pool_keeps_the_private_maven_home(self):
        script = (ROOT / 'scripts/jenkins_verify.sh').read_text(encoding='utf-8')
        prefix = script.split('python3 scripts/prepare_dependencies.py', 1)[0]
        exports = [line for line in prefix.splitlines() if line.startswith('export JAVA_TOOL_OPTIONS=')]
        self.assertEqual(len(exports), 1)
        pool = '-Djava.util.concurrent.ForkJoinPool.common.parallelism=2'
        for inherited in ('', '-Dmaven.repo.local=/isolated'):
            env = dict(os.environ, JAVA_TOOL_OPTIONS=inherited)
            actual = subprocess.check_output(
                ['bash', '-eu', '-c', exports[0] + '; printenv JAVA_TOOL_OPTIONS'], env=env, text=True)
            self.assertEqual(actual.strip(), (inherited + ' ' + pool).strip())

    @unittest.skipUnless(os.name == 'posix', 'Linux client fixture')
    def test_client_native_libraries_do_not_unpack_to_noexec_tmp_or_evidence(self):
        script = (ROOT / 'scripts/jenkins_client.sh').read_text(encoding='utf-8')
        prefix = script.split('    setsid bash', 1)[0]
        setup = [s for s in prefix.splitlines() if s.startswith(('native_dir=', 'export JAVA_TOOL_OPTIONS='))]
        self.assertEqual(len(setup), 2)
        with tempfile.TemporaryDirectory() as root:
            (pathlib.Path(root) / 'build').mkdir()
            env = dict(os.environ, JAVA_TOOL_OPTIONS='-Dmaven.repo.local=/isolated', module=root)
            seen = set()
            for _ in range(2):
                output = subprocess.check_output(['bash', '-eu', '-c',
                    '\n'.join(setup + ['echo "$native_dir"', 'printenv JAVA_TOOL_OPTIONS'])],
                    env=env, text=True)
                path, options = output.strip().splitlines()
                folder = pathlib.Path(path)
                self.assertEqual(folder.parent, pathlib.Path(root) / 'build')
                self.assertTrue(folder.name.startswith('bge-natives.'))
                self.assertEqual(folder.stat().st_mode & 0o777, 0o700)
                self.assertNotIn(path, seen)
                seen.add(path)
                self.assertIn(env['JAVA_TOOL_OPTIONS'], options)
                for prop in ['org.lwjgl.system.SharedLibraryExtractPath', 'io.netty.native.workdir', 'jna.tmpdir']:
                    self.assertIn(f'-D{prop}={path}', options)

    @unittest.skipUnless(os.name == 'posix', 'Linux client fixture')
    def test_software_render_settings_are_isolated_to_fresh_forge_clients(self):
        script = (ROOT / 'scripts/jenkins_client.sh').read_text(encoding='utf-8')
        setup = script[script.index('client_timeout=10m'):script.index('    level=$(find')]
        setup = setup[:setup.rindex('if [[')] + 'echo "$client_timeout"'
        with tempfile.TemporaryDirectory() as module:
            for mode, suffix in [('integrated', ''), ('dedicated', '-dedicated')]:
                env = dict(os.environ, module=module, target='forge-1.20.1', mode=mode)
                command = ['bash', '-eu', '-c', setup]
                self.assertEqual(subprocess.check_output(command, env=env, text=True).strip(), '15m')
                options = pathlib.Path(module) / ('run-client-integration' + suffix) / 'options.txt'
                self.assertIn('renderDistance:3', options.read_text().splitlines())
                options.write_text('untouched')
                self.assertNotEqual(subprocess.run(command, env=env, capture_output=True).returncode, 0)
                self.assertEqual(options.read_text(), 'untouched')
                env['target'] = 'neoforge-1.21.1'
                self.assertEqual(subprocess.check_output(command, env=env, text=True).strip(), '10m')

    def test_readme_keeps_supported_minimums_and_valid_packetweave_link(self):
        readme = (ROOT / "README.md").read_text(encoding="utf-8")
        self.assertIn("Building Gadgets 2 1.0.8+", readme)
        self.assertIn("Building Gadgets 3.8.4+", readme)
        self.assertIn("[PacketWeave 0.1.3+](https://github.com/UpperMoon0/PacketWeave)", readme)


if __name__ == "__main__":
    unittest.main()
