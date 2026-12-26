package com.mcumod.client.assistant.voice;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Windows: one PowerShell kept running with its engines loaded. The voices of Windows 10 and later first (WinRT: Julie, Paul,
 * Mark), then those of System.Speech that are not the same ones. For each sentence it is given the engine, the file to read,
 * the file to write and the voice, on one line, and answers {@code OK} or {@code ERR}. It ends when the game does: there is
 * nothing left to read.
 */
final class WindowsSpeech implements SpeechEngine {

	/** Lists the voices, then one sentence for each line read. */
	private static final String SCRIPT = """
			$ErrorActionPreference = 'Stop'
			try { [Console]::InputEncoding = New-Object System.Text.UTF8Encoding $false } catch {}
			try { [Console]::OutputEncoding = New-Object System.Text.UTF8Encoding $false } catch {}
			function Await($op, [Type]$type) {
			  $task = $asTask.MakeGenericMethod($type).Invoke($null, @($op))
			  if (-not $task.Wait(15000)) { throw 'WinRT does not answer' }
			  $task.Result
			}
			$rt = $null
			$rtVoices = @{}
			try {
			  Add-Type -AssemblyName System.Runtime.WindowsRuntime
			  $null = [Windows.Storage.Streams.DataReader, Windows.Storage.Streams, ContentType = WindowsRuntime]
			  $rtType = [Windows.Media.SpeechSynthesis.SpeechSynthesizer, Windows.Media.SpeechSynthesis, ContentType = WindowsRuntime]
			  $asTask = [System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' } | Select-Object -First 1
			  $rt = New-Object Windows.Media.SpeechSynthesis.SpeechSynthesizer
			  foreach ($v in $rtType::AllVoices) {
			    $rtVoices[$v.DisplayName] = $v
			    [Console]::Out.WriteLine('VOICE|rt|' + $v.DisplayName + '|' + $v.Language + '|' + $v.Gender)
			  }
			} catch { $rt = $null }
			$s = $null
			try {
			  Add-Type -AssemblyName System.Speech
			  $s = New-Object System.Speech.Synthesis.SpeechSynthesizer
			  $f = New-Object System.Speech.AudioFormat.SpeechAudioFormatInfo(22050, [System.Speech.AudioFormat.AudioBitsPerSample]::Sixteen, [System.Speech.AudioFormat.AudioChannel]::Mono)
			  foreach ($i in $s.GetInstalledVoices()) { if ($i.Enabled) { $v = $i.VoiceInfo; [Console]::Out.WriteLine('VOICE|sapi|' + $v.Name + '|' + $v.Culture.Name + '|' + $v.Gender) } }
			} catch { $s = $null }
			[Console]::Out.WriteLine('READY'); [Console]::Out.Flush()
			while ($null -ne ($line = [Console]::In.ReadLine())) {
			  $p = $line.Split('|')
			  try {
			    $ssml = [IO.File]::ReadAllText($p[1], [Text.Encoding]::UTF8)
			    if ($p[0] -eq 'rt') {
			      if ($rtVoices.ContainsKey($p[3])) { $rt.Voice = $rtVoices[$p[3]] }
			      $stream = Await ($rt.SynthesizeSsmlToStreamAsync($ssml)) ([Windows.Media.SpeechSynthesis.SpeechSynthesisStream])
			      $size = [uint32]$stream.Size
			      $reader = New-Object Windows.Storage.Streams.DataReader($stream.GetInputStreamAt(0))
			      $null = Await ($reader.LoadAsync($size)) ([uint32])
			      $bytes = New-Object byte[] $size
			      $reader.ReadBytes($bytes)
			      [IO.File]::WriteAllBytes($p[2], $bytes)
			      $reader.Dispose(); $stream.Dispose()
			    } else {
			      $s.SetOutputToWaveFile($p[2], $f)
			      $s.SpeakSsml($ssml)
			      $s.SetOutputToNull()
			    }
			    [Console]::Out.WriteLine('OK')
			  } catch {
			    try { if ($s) { $s.SetOutputToNull() } } catch {}
			    [Console]::Out.WriteLine('ERR|' + ($_.Exception.Message -replace '[\\r\\n]+', ' '))
			  }
			  [Console]::Out.Flush()
			}
			""";
	private static final long START_SECONDS = 30, SPEAK_SECONDS = 20;

	private Process process;
	private Writer input;
	private BlockingQueue<String> output;
	private List<OsVoice> voices = List.of();
	/** Those that go through WinRT. */
	private final Set<String> modern = new HashSet<>();

	private WindowsSpeech() {
	}

	static WindowsSpeech start() throws IOException {
		WindowsSpeech speech = new WindowsSpeech();
		speech.launch();
		return speech;
	}

	/** {@code VOICE|engine|name|culture|gender}. True for WinRT. "Hortense" and "Hortense Desktop" are the same one: the first counts. */
	static Map<OsVoice, Boolean> parseVoices(List<String> lines) {
		Map<OsVoice, Boolean> out = new LinkedHashMap<>();
		Set<String> seen = new HashSet<>();
		for (String line : lines) {
			String[] parts = line.split("\\|");
			if (parts.length < 5 || !parts[0].equals("VOICE") || parts[2].isBlank()) continue;
			String name = parts[2].strip();
			if (!seen.add(name.replaceFirst("(?i)\\s+Desktop$", "").toLowerCase(Locale.ROOT))) continue;
			out.put(new OsVoice(name, parts[3].strip(), switch (parts[4].strip()) {
				case "Female" -> OsVoice.Gender.FEMALE;
				case "Male" -> OsVoice.Gender.MALE;
				default -> OsVoice.Gender.ANY;
			}), parts[1].equals("rt"));
		}
		return out;
	}

	private void launch() throws IOException {
		String root = System.getenv("SystemRoot");
		// The whole path: never another one that would lie in the folder of the game.
		String shell = Path.of(root == null ? "C:\\Windows" : root, "System32", "WindowsPowerShell", "v1.0", "powershell.exe").toString();
		process = new ProcessBuilder(shell, "-NoLogo", "-NoProfile", "-NonInteractive", "-EncodedCommand",
				Base64.getEncoder().encodeToString(SCRIPT.getBytes(StandardCharsets.UTF_16LE))).redirectError(ProcessBuilder.Redirect.DISCARD).start();
		input = new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8);
		Process mine = process;
		BlockingQueue<String> lines = output = new LinkedBlockingQueue<>();
		Thread.ofPlatform().daemon().name("MCU voices").start(() -> {
			try (BufferedReader reader = new BufferedReader(new InputStreamReader(mine.getInputStream(), StandardCharsets.UTF_8))) {
				for (String line; (line = reader.readLine()) != null; ) lines.add(line.strip());
			} catch (IOException ignored) {
				// It was stopped.
			}
		});
		List<String> list = new ArrayList<>();
		for (String line; !(line = next(START_SECONDS)).equals("READY"); ) list.add(line);
		Map<OsVoice, Boolean> found = parseVoices(list);
		found.forEach((voice, winrt) -> {
			if (winrt) modern.add(voice.name());
		});
		voices = List.copyOf(found.keySet());
	}

	private String next(long seconds) throws IOException {
		try {
			String line = output.poll(seconds, TimeUnit.SECONDS);
			if (line != null) return line;
			close();
			throw new IOException("PowerShell does not answer");
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			close();
			throw new IOException("interrupted", e);
		}
	}

	@Override
	public List<OsVoice> voices() {
		return voices;
	}

	@Override
	public byte[] synthesize(String text, OsVoice voice, OsVoice.Style style) throws IOException {
		if (process == null || !process.isAlive()) launch();
		return SpeechEngine.throughFiles(SpeechText.ssml(text, voice, style), (in, out) -> {
			input.write((modern.contains(voice.name()) ? "rt" : "sapi") + "|" + in + "|" + out + "|" + voice.name() + "\n");
			input.flush();
			String answer = next(SPEAK_SECONDS);
			if (!answer.equals("OK")) throw new IOException("Windows speech: " + answer);
		});
	}

	@Override
	public void close() {
		Process mine = process;
		process = null;
		if (mine != null) mine.destroyForcibly();
	}
}
