import com.k2fsa.sherpa.onnx.*;

/** The DJ's voice (Pocket TTS) made on its own, outside the tests: does sherpa-onnx's Linux library load the voice on
 *  this machine? (rebuild.yml, to tell a crash of the library on this Linux from one that earlier tests cause.) */
public class VoiceCheck {
    public static void main(String[] a) {
        String d = a[0] + "/";
        var pocket = OfflineTtsPocketModelConfig.builder().setLmMain(d + "lm_main.int8.onnx").setLmFlow(d + "lm_flow.int8.onnx")
            .setEncoder(d + "encoder.onnx").setDecoder(d + "decoder.int8.onnx").setTextConditioner(d + "text_conditioner.onnx")
            .setVocabJson(d + "vocab.json").setTokenScoresJson(d + "token_scores.json").build();
        var model = OfflineTtsModelConfig.builder().setPocket(pocket).setNumThreads(2).build();
        var tts = new OfflineTts(OfflineTtsConfig.builder().setModel(model).build());
        System.out.println("VOICE ALONE" + ": made (" + tts.getSampleRate() + " Hz)");
    }
}
