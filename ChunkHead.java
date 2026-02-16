public class ChunkHead {
    public Article article;
    public int chunkIndex;
    public int articleIndex;

    public ChunkHead(Article article, int chunkIndex, int articleIndex) {
        this.article = article;
        this.chunkIndex = chunkIndex;
        this.articleIndex = articleIndex;
    }
}