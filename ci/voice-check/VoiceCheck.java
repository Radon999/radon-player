import com.k2fsa.sherpa.onnx.*;

/** The DJ's voice (Pocket TTS) made on its own, outside the tests: does sherpa-onnx's Linux library load the voice on
 *  this machine? (rebuild.yml, to tell a crash of the library on this Linux from one that earlier tests cause.) */
public class VoiceCheck {
    public static void main(String[] a) throws Exception {
        String d = a[0] + "/";
        // "skia": Skia (Compose's drawing, which the real app always has loaded) draws first, as in the app
        if (a.length > 1 && a[1].equals("skia")) {
            Class<?> surface = Class.forName("org.jetbrains.skia.Surface");
            Object companion = surface.getField("Companion").get(null);
            Object s = companion.getClass().getMethod("makeRasterN32Premul", int.class, int.class).invoke(companion, 64, 64);
            System.out.println("SKIA: drew (" + s.getClass().getSimpleName() + ")");
        }
        var pocket = OfflineTtsPocketModelConfig.builder().setLmMain(d + "lm_main.int8.onnx").setLmFlow(d + "lm_flow.int8.onnx")
            .setEncoder(d + "encoder.onnx").setDecoder(d + "decoder.int8.onnx").setTextConditioner(d + "text_conditioner.onnx")
            .setVocabJson(d + "vocab.json").setTokenScoresJson(d + "token_scores.json").build();
        var model = OfflineTtsModelConfig.builder().setPocket(pocket).setNumThreads(2).build();
        var tts = new OfflineTts(OfflineTtsConfig.builder().setModel(model).build());
        System.out.println((a.length > 1 ? "VOICE AFTER SKIA" : "VOICE ALONE") + ": made (" + tts.getSampleRate() + " Hz)");
    }
}
