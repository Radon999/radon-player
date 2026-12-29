// Radon Player: listens to the songs that have a mood example, whole, and saves measurements of them (no sound).
// Only reads your music. C# 5, so Windows' own PowerShell can run it.
using System; using System.Collections.Generic; using System.Diagnostics; using System.IO; using System.IO.Compression;
using System.Linq; using System.Text; using System.Text.RegularExpressions; using System.Threading;
public static class RadonListen {
  const int SR = 22050, N = 1024, HOP = 512, BANDS = 40, STEP = 8; // a spectrum every 8 frames (0.19 s)
  static double[] win = new double[N]; static int[] lo = new int[BANDS + 2];
  static float[] cosT = new float[N / 2], sinT = new float[N / 2];
  static void Init() {
    for (int i = 0; i < N; i++) win[i] = 0.5 - 0.5 * Math.Cos(2 * Math.PI * i / N);
    for (int i = 0; i < N / 2; i++) { cosT[i] = (float)Math.Cos(-2 * Math.PI * i / N); sinT[i] = (float)Math.Sin(-2 * Math.PI * i / N); }
    double a = Mel(30), b = Mel(11000);
    for (int i = 0; i < BANDS + 2; i++) { lo[i] = (int)Math.Round(Hz(a + (b - a) * i / (BANDS + 1)) * N / SR); if (i > 0 && lo[i] <= lo[i - 1]) lo[i] = lo[i - 1] + 1; }
  }
  static double Mel(double f) { return 2595 * Math.Log10(1 + f / 700); }
  static double Hz(double m) { return 700 * (Math.Pow(10, m / 2595) - 1); }
  static void Fft(float[] re, float[] im) {
    int n = re.Length;
    for (int i = 1, j = 0; i < n; i++) { int bit = n >> 1; for (; (j & bit) != 0; bit >>= 1) j ^= bit; j ^= bit; if (i < j) { float t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t; } }
    for (int len = 2; len <= n; len <<= 1) { int h = len / 2, st = n / len;
      for (int i = 0; i < n; i += len) for (int k = 0; k < h; k++) { float wr = cosT[k * st], wi = sinT[k * st]; int p = i + k, q = p + h;
        float tr = re[q] * wr - im[q] * wi, ti = re[q] * wi + im[q] * wr; re[q] = re[p] - tr; im[q] = im[p] - ti; re[p] += tr; im[p] += ti; } }
  }
  static int Db(double p) { return (int)Math.Max(0, Math.Min(127, Math.Round(10 * Math.Log10(p + 1e-12) + 100))); } // a dB a step, -100..27 dB
  static readonly int[] EdgeHz = { 20, 150, 500, 2000, 11025 };
  // What is kept: each 0.19 s the loudness of 40 bands (as changes); every 46 ms how much 4 bands jump; each second, for 8 bands, how drum-like it is
  public static byte[] Measure(Stream pcm) {
    MemoryStream spec = new MemoryStream(), jump = new MemoryStream(), drum = new MemoryStream(), noise = new MemoryStream(), rmsS = new MemoryStream();
    float[] buf = new float[N]; byte[] raw = new byte[HOP * 2]; float[] re = new float[N], im = new float[N];
    int bins = N / 2 + 1; double[] prev = new double[bins]; double[] acc = new double[BANDS]; int[] was = new int[BANDS]; int wasR = 0; double[] big = new double[4]; int inStep = 0; long frames = 0; int filled = 0;
    double[] prevMag = new double[bins]; List<double[]> sec = new List<double[]>(); int fps = 43;
    while (true) {
      int got = 0; while (got < raw.Length) { int r = pcm.Read(raw, got, raw.Length - got); if (r <= 0) break; got += r; }
      if (got < raw.Length) break;
      Array.Copy(buf, HOP, buf, 0, N - HOP);
      double sq = 0, peak = 0;
      for (int i = 0; i < HOP; i++) { float v = (short)(raw[2 * i] | (raw[2 * i + 1] << 8)) / 32768f; buf[N - HOP + i] = v; sq += v * v; if (Math.Abs(v) > peak) peak = Math.Abs(v); }
      if (++filled < 2) continue;
      for (int i = 0; i < N; i++) { re[i] = (float)(buf[i] * win[i]); im[i] = 0; }
      Fft(re, im);
      double[] mag = new double[bins]; for (int k = 0; k < bins; k++) mag[k] = Math.Sqrt(re[k] * re[k] + im[k] * im[k]);
      for (int b = 0; b < BANDS; b++) { double s = 0; int c = 0; for (int k = lo[b]; k < Math.Max(lo[b] + 1, lo[b + 2]) && k < bins; k++) { s += mag[k] * mag[k]; c++; } acc[b] += s / Math.Max(1, c); }
      if (++inStep == STEP) { for (int b = 0; b < BANDS; b++) { int d = Db(acc[b] / STEP / 1000); spec.WriteByte((byte)(d - was[b])); was[b] = d; acc[b] = 0; } inStep = 0; int q = Db(sq / HOP); rmsS.WriteByte((byte)(q - wasR)); wasR = q; }
      for (int e = 0; e < 4; e++) { double f = 0; int c = 0; for (int k = Math.Max(1, EdgeHz[e] * N / SR); k < Math.Min(bins, EdgeHz[e + 1] * N / SR); k++) { f += Math.Max(0, Math.Log(1 + 100 * mag[k]) - Math.Log(1 + 100 * prev[k])); c++; }
        big[e] = Math.Max(big[e], 100 * f / Math.Max(1, c)); }
      if (frames % 2 == 1) { int[] v = new int[4]; for (int e = 0; e < 4; e++) { v[e] = (int)Math.Min(15, Math.Round(1.5 * Math.Sqrt(big[e]))); big[e] = 0; } jump.WriteByte((byte)(v[0] | v[1] << 4)); jump.WriteByte((byte)(v[2] | v[3] << 4)); }
      prev = mag; sec.Add(mag); frames++;
      if (sec.Count == fps) { Drums(sec, drum, noise); sec.Clear(); }
    }
    MemoryStream o = new MemoryStream(); BinaryWriter w = new BinaryWriter(o);
    w.Write((byte)2); w.Write((int)frames);
    foreach (MemoryStream m in new[] { spec, rmsS, jump, drum, noise }) { byte[] x = m.ToArray(); w.Write(x.Length); w.Write(x); }
    w.Flush(); return o.ToArray();
  }
  static readonly int[] DrumHz = { 20, 80, 160, 320, 640, 1280, 2560, 5120, 11025 };
  // Drum-like: louder than its own neighbours in time while spread over frequencies (the middle of 9 frames against the middle of 17 bins)
  static void Drums(List<double[]> s, Stream drum, Stream noise) {
    int T = s.Count, bins = s[0].Length; double[] a = new double[8], t = new double[8], flat = new double[8], lin = new double[8]; int[] cnt = new int[8]; double[] w9 = new double[9], w17 = new double[17];
    for (int x = 2; x < T; x += 5) for (int e = 0; e < 8; e++) {
      int k0 = Math.Max(1, DrumHz[e] * N / SR), k1 = Math.Min(bins, Math.Max(k0 + 1, DrumHz[e + 1] * N / SR)); int skip = Math.Max(1, (k1 - k0) / 24);
      for (int k = k0; k < k1; k += skip) {
        for (int i = 0; i < 9; i++) w9[i] = s[Math.Max(0, Math.Min(T - 1, x + i - 4))][k];
        for (int i = 0; i < 17; i++) w17[i] = s[x][Math.Max(0, Math.Min(bins - 1, k + i - 8))];
        Array.Sort(w9); Array.Sort(w17); double h = w9[4] * w9[4], p = w17[8] * w17[8], v = s[x][k] * s[x][k];
        t[e] += v; a[e] += v * p / (p + h + 1e-12); flat[e] += Math.Log(v + 1e-10); lin[e] += v; cnt[e]++; } }
    for (int e = 0; e < 8; e++) { drum.WriteByte((byte)Math.Round(255 * Math.Min(1, a[e] / (t[e] + 1e-9)))); noise.WriteByte((byte)Math.Round(255 * Math.Min(1, Math.Exp(flat[e] / Math.Max(1, cnt[e])) / (lin[e] / Math.Max(1, cnt[e]) + 1e-10)))); }
  }
  static string Un(string s) { return Regex.Replace(s, @"\\(u([0-9a-fA-F]{4})|.)", delegate(Match m) { if (m.Groups[2].Success) return ((char)Convert.ToInt32(m.Groups[2].Value, 16)).ToString(); char c = m.Groups[1].Value[0]; return c == 'n' ? "\n" : c == 't' ? "\t" : c.ToString(); }); }
  static string Key(string s) { s = Regex.Replace(s.ToLowerInvariant(), @"\(.*?\)|\[.*?\]", ""); return Regex.Replace(s, "[^a-z0-9]", ""); }
  static Process Start(string ff, string args) { ProcessStartInfo i = new ProcessStartInfo(ff, args); i.UseShellExecute = false; i.RedirectStandardOutput = true; i.RedirectStandardError = true; i.RedirectStandardInput = true; i.CreateNoWindow = true; Process p = Process.Start(i); p.StandardInput.Close(); p.ErrorDataReceived += delegate { }; p.BeginErrorReadLine(); return p; }
  static string Lyrics(string ff, string path) {
    using (Process p = Start(ff, "-v error -nostdin -i \"" + path + "\" -f ffmetadata -")) {
      string t = new StreamReader(p.StandardOutput.BaseStream, Encoding.UTF8).ReadToEnd(); p.WaitForExit();
      Match m = Regex.Match(t, @"^(lyrics|unsyncedlyrics|lyrics-[^=\n]*|uslt[^=\n]*)=((?:\\\n|[^\n])*)", RegexOptions.IgnoreCase | RegexOptions.Multiline);
      return m.Success ? Regex.Replace(m.Groups[2].Value, @"\\(\n|.)", "$1") : ""; } }
  static readonly Regex Str = new Regex("\"((?:[^\"\\\\]|\\\\.)*)\"");
  public static int Run(string ff, string data, string outDir, int limit) {
    Init(); string moods = Path.Combine(data, "moods.json"), ex = Path.Combine(data, "mood-examples.json");
    if (!File.Exists(moods) || !File.Exists(ex)) { Console.WriteLine("Couldn't find Radon Player's moods in " + data); return 2; }
    string mj = File.ReadAllText(moods, Encoding.UTF8), ej = File.ReadAllText(ex, Encoding.UTF8);
    // the songs that have an example (title and first artist)
    HashSet<string> want = new HashSet<string>();
    foreach (Match m in Regex.Matches(ej, "\"title\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"\\s*,\\s*\"artist\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")) want.Add(Key(Un(m.Groups[1].Value)) + "|" + Key(Regex.Split(Un(m.Groups[2].Value), "[,&]")[0]));
    foreach (Match m in Regex.Matches(ej, "\"([^\"\\\\\\t]*(?:\\\\[^t][^\"\\\\\\t]*)*)\\\\t([^\"\\\\\\t]*(?:\\\\[^t][^\"\\\\\\t]*)*)\\\\t")) want.Add(Key(Un(m.Groups[1].Value)) + "|" + Key(Regex.Split(Un(m.Groups[2].Value), "[,&]")[0]));
    string extra = Path.Combine(outDir, "list.txt"); if (File.Exists(extra)) foreach (string l in File.ReadAllLines(extra)) if (l.Contains("|")) want.Add(l.Trim());
    Dictionary<string, List<string>> byTitle = new Dictionary<string, List<string>>(); foreach (string k in want) { string[] p = k.Split('|'); if (p[0] == "" || p[1] == "") continue; if (!byTitle.ContainsKey(p[0])) byTitle[p[0]] = new List<string>(); byTitle[p[0]].Add(p[1]); }
    List<string> songs = new List<string>();
    foreach (Match m in Regex.Matches(mj, "\"((?:[^\"\\\\]|\\\\.)*)\"\\s*:\\s*\\{\\s*\"mtime\"")) {
      string path = Un(m.Groups[1].Value); string name = path.Split('\\', '/').Last(); int dot = name.LastIndexOf('.'); if (dot > 0) name = name.Substring(0, dot);
      string whole = Key(path); List<string> titles = new List<string>(); titles.Add(Key(Regex.Replace(name, @"^\d+[\s.\-]+", ""))); foreach (string part in Regex.Split(name, @"\s-\s")) titles.Add(Key(part));
      int end = Math.Min(mj.Length, m.Index + m.Length + 4000); Match s = Regex.Match(mj.Substring(m.Index + m.Length, end - m.Index - m.Length), "^[^}]*(?:\\{[^}]*\\}[^}]*)*?\"song\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
      if (s.Success) { string[] q = Un(s.Groups[1].Value).Split('|'); titles.Add(Key(q[0])); if (q.Length > 1) whole += Key(q[1]); }
      if (titles.Any(delegate(string t) { return byTitle.ContainsKey(t) && byTitle[t].Any(delegate(string a) { return whole.Contains(a); }); }) && File.Exists(path)) songs.Add(path); }
    songs = songs.Distinct().ToList(); if (limit > 0) songs = songs.Take(limit).ToList();
    Console.WriteLine(songs.Count + " songs to listen to, all the way through. You can keep using the PC."); if (songs.Count == 0) return 3;
    string parts = Path.Combine(outDir, "songs"); Directory.CreateDirectory(parts);
    int next = -1, done = 0, bad = 0; DateTime t0 = DateTime.Now; object gate = new object(); List<Thread> ts = new List<Thread>(); StringBuilder index = new StringBuilder();
    for (int n = 0; n < Math.Max(1, Math.Min(6, Environment.ProcessorCount / 2)); n++) { Thread th = new Thread(delegate() {
      while (true) { int i = Interlocked.Increment(ref next); if (i >= songs.Count) return; string path = songs[i], id = Id(path), f = Path.Combine(parts, id + ".bin"), ly = Path.Combine(parts, id + ".txt"); bool ok = true;
        try { if (!File.Exists(f)) { byte[] r; using (Process p = Start(ff, "-v error -nostdin -i \"" + path + "\" -map 0:a:0 -ac 1 -ar 22050 -f s16le -")) { r = Measure(p.StandardOutput.BaseStream); p.WaitForExit(); }
            ok = r.Length > 5000; if (ok) { File.WriteAllText(ly, Lyrics(ff, path), Encoding.UTF8); File.WriteAllBytes(f + ".tmp", r); File.Move(f + ".tmp", f); } } }
        catch (Exception e) { ok = false; lock (gate) Console.WriteLine("\n  couldn't read one: " + e.Message); }
        lock (gate) { done++; if (!ok) bad++; else index.Append(id).Append('\t').Append(path).Append('\n'); double left = (DateTime.Now - t0).TotalMinutes / done * (songs.Count - done); Console.Write("\r  " + done + " of " + songs.Count + ", about " + Math.Ceiling(left) + " min left      "); } } });
      th.IsBackground = true; th.Priority = ThreadPriority.BelowNormal; th.Start(); ts.Add(th); }
    foreach (Thread th in ts) th.Join();
    Console.WriteLine(); File.WriteAllText(Path.Combine(outDir, "index.txt"), index.ToString(), Encoding.UTF8);
    // the files to send: at most 24 MB each
    foreach (string old in Directory.GetFiles(outDir, "radon-listen-*.zip")) File.Delete(old);
    List<string> all = new List<string>(); all.Add(Path.Combine(outDir, "index.txt")); all.Add(moods); all.Add(ex); foreach (string line in index.ToString().Split('\n')) if (line != "") { all.Add(Path.Combine(parts, line.Split('\t')[0] + ".bin")); all.Add(Path.Combine(parts, line.Split('\t')[0] + ".txt")); }
    int z = 0, at = 0; while (at < all.Count) { z++; string zp = Path.Combine(outDir, "radon-listen-" + z + ".zip");
      using (FileStream fs = new FileStream(zp, FileMode.Create)) using (ZipArchive za = new ZipArchive(fs, ZipArchiveMode.Create)) while (at < all.Count && fs.Position < 24000000) { ZipArchiveEntry en = za.CreateEntry(Path.GetFileName(all[at]), CompressionLevel.Optimal); using (Stream es = en.Open()) { byte[] x = File.ReadAllBytes(all[at]); es.Write(x, 0, x.Length); } at++; } }
    Console.WriteLine("Done: " + (done - bad) + " songs" + (bad > 0 ? " (" + bad + " couldn't be read)" : "") + ", " + z + " file" + (z == 1 ? "" : "s") + " to send."); return 0;
  }
  static string Id(string s) { ulong h = 14695981039346656037UL; foreach (byte b in Encoding.UTF8.GetBytes(s)) { h ^= b; h *= 1099511628211UL; } return h.ToString("x16"); }
}
