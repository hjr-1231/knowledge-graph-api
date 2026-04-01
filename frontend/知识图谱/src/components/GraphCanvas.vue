<template>
  <div class="graph-canvas" ref="canvasRef"></div>
</template>

<script setup lang="ts">
import { ref, onMounted, watch, onBeforeUnmount } from 'vue';
import cytoscape from 'cytoscape';
import { layoutConfig, styleConfig } from '../utils/cytoscapeConfig';
import { jsPDF } from 'jspdf';
import { saveAs } from 'file-saver';

// 声明Image类型
declare var Image: { new(): HTMLImageElement; };

const props = defineProps<{
  elements: any[];
}>();

// 定义关系类型
interface Relation {
  type: string;
  nodeId: string;
  nodeName: string;
  relation: string;
}

const emit = defineEmits<{
  'node-click': [nodeData: any, relations: Relation[]];
}>();

const canvasRef = ref<HTMLElement | null>(null);
let cy: any = null;

onMounted(() => {
  if (canvasRef.value) {
    initCytoscape();
  }
});

watch(() => props.elements, (newElements) => {
  if (cy) {
    cy.remove(cy.elements());
    cy.add(newElements);
    cy.layout(layoutConfig).run();
  }
}, { deep: true });

onBeforeUnmount(() => {
  if (cy) {
    cy.destroy();
  }
});

const initCytoscape = () => {
  if (!canvasRef.value) return;

  cy = cytoscape({
    container: canvasRef.value,
    elements: props.elements,
    style: styleConfig as any,
    layout: layoutConfig as any
  });

  // 节点点击事件
  cy.on('tap', 'node', (event: any) => {
    const node = event.target;
    const nodeData = node.data();

    // 获取节点的直接关系
    const relations: Relation[] = [];

    // 出边（从当前节点出发的关系）
    node.outgoers('node').forEach((targetNode: any) => {
      const edge = node.edgesWith(targetNode);
      if (edge && edge.length > 0) {
        const edgeData = edge[0].data();
        relations.push({
          type: '出边',
          nodeId: targetNode.data().id,
          nodeName: targetNode.data().name,
          relation: edgeData.relation || ''
        });
      }
    });

    // 入边（指向当前节点的关系）
    node.incomers('node').forEach((sourceNode: any) => {
      const edge = sourceNode.edgesWith(node);
      if (edge && edge.length > 0) {
        const edgeData = edge[0].data();
        relations.push({
          type: '入边',
          nodeId: sourceNode.data().id,
          nodeName: sourceNode.data().name,
          relation: edgeData.relation || ''
        });
      }
    });

    emit('node-click', nodeData, relations);
  });

  // 点击空白处取消选中
  cy.on('tap', (event: any) => {
    if (event.target === cy) {
      emit('node-click', null, []);
    }
  });
};

const resetView = () => {
  if (cy) {
    // 重新加载视图：移除所有元素，重新添加，然后应用布局
    cy.remove(cy.elements());
    cy.add(props.elements);
    cy.layout(layoutConfig).run();
  }
};

const filterByLevel = (level: number) => {
  if (cy) {
    if (level === 0) {
      // 显示所有节点和边
      cy.nodes().show();
      cy.edges().show();
    } else {
      // 只显示指定层级的节点，不显示任何边
      cy.nodes().hide();
      cy.edges().hide();

      const levelNodes = cy.nodes(`[level = ${level}]`);
      levelNodes.show();
    }
  }
};

const searchNodes = (query: string) => {
  if (cy) {
    if (!query) {
      // 显示所有节点
      cy.nodes().show();
      cy.edges().show();
      return;
    }

    // 隐藏所有节点
    cy.nodes().hide();
    cy.edges().hide();

    // 显示匹配的节点
    const matchedNodes = cy.nodes(`[name *= "${query}"]`);
    matchedNodes.show();

    // 显示与匹配节点相连的边
    matchedNodes.connectedEdges().show();

    // 显示与这些边相连的其他节点
    matchedNodes.connectedEdges().connectedNodes().show();
  }
};

const exportGraph = (exportType: string) => {
  if (cy) {
    switch (exportType) {
      case 'png':
        exportAsPNG();
        break;
      case 'pdf':
        exportAsPDF();
        break;
      case 'json':
        exportAsJSON();
        break;
      default:
        console.error('不支持的导出类型');
    }
  }
};

const exportAsPNG = () => {
  if (cy) {
    try {
      console.log('开始PNG导出');

      // 提高分辨率，避免缓存
      const pngData = cy.png({
        output: 'base64',
        scale: 2, // 提高分辨率
        full: true // 导出整个图谱
      });

      console.log('获取PNG数据成功，数据长度:', pngData.length);
      console.log('PNG数据前50个字符:', pngData.substring(0, 50));

      // 检查pngData格式
      if (!pngData || typeof pngData !== 'string') {
        throw new Error('获取的PNG数据格式错误');
      }

      let base64Data = pngData;
      // 检查是否包含data:image/png;base64,前缀
      if (pngData.startsWith('data:image/png;base64,')) {
        // 提取base64数据
        base64Data = pngData.split(',')[1];
        console.log('提取base64数据成功，长度:', base64Data.length);
      } else {
        // 直接使用数据，可能已经是纯base64格式
        console.log('PNG数据没有包含data:image/png;base64,前缀，直接使用');
      }

      // 转换base64为Blob
      const byteCharacters = atob(base64Data);
      console.log('解码base64数据成功，长度:', byteCharacters.length);

      const byteNumbers = new Array(byteCharacters.length);
      for (let i = 0; i < byteCharacters.length; i++) {
        byteNumbers[i] = byteCharacters.charCodeAt(i);
      }

      const byteArray = new Uint8Array(byteNumbers);
      console.log('创建Uint8Array成功，长度:', byteArray.length);

      const blob = new Blob([byteArray], { type: 'image/png' });
      console.log('创建Blob成功，大小:', blob.size);

      // 使用file-saver保存文件，添加时间戳避免缓存
      const timestamp = new Date().getTime();
      console.log('准备保存文件:', `knowledge-graph-${timestamp}.png`);
      saveAs(blob, `knowledge-graph-${timestamp}.png`);
      console.log('PNG导出成功');
    } catch (error: any) {
      console.error('PNG导出失败:', error);
      console.error('错误详情:', error.message);
      console.error('错误堆栈:', error.stack);
      alert('PNG导出失败，请重试\n错误原因: ' + (error.message || '未知错误'));
    }
  }
};

const exportAsPDF = () => {
  if (cy) {
    try {
      console.log('开始PDF导出');

      // 获取图谱的实际边界框
      const bounds = cy.elements().boundingBox();
      const graphWidth = bounds.w;
      const graphHeight = bounds.h;
      const graphRatio = graphWidth / graphHeight;
      console.log('图谱边界:', bounds);
      console.log('图谱宽高比:', graphRatio, '宽度:', graphWidth, '高度:', graphHeight);

      // 获取图谱的PNG数据，使用足够的分辨率
      const pngData = cy.png({
        output: 'base64',
        scale: 2, // 提高分辨率，确保清晰度
        full: true, // 导出整个图谱
        bg: 'white' // 设置白色背景，避免透明背景导致的问题
      }) as string;

      console.log('获取PNG数据成功，数据长度:', pngData.length);

      // 确定PDF页面方向
      const pdfOrientation = graphRatio > 1 ? 'l' : 'p';

      // 创建PDF
      const pdf = new jsPDF(pdfOrientation, 'mm', 'a4');

      // 计算PDF页面的尺寸
      const pageWidth = pdf.internal.pageSize.getWidth();
      const pageHeight = pdf.internal.pageSize.getHeight();

      // 计算PDF页面的最大可用尺寸
      const maxWidth = pageWidth - 20; // 边距10mm
      const maxHeight = pageHeight - 20; // 边距10mm

      // 计算图像尺寸，保持图谱的实际宽高比
      let imgWidth, imgHeight;
      const pageRatio = maxWidth / maxHeight;

      if (graphRatio > pageRatio) {
        // 图像比页面更宽，以宽度为基准
        imgWidth = maxWidth;
        imgHeight = imgWidth / graphRatio;
      } else {
        // 图像比页面更高，以高度为基准
        imgHeight = maxHeight;
        imgWidth = imgHeight * graphRatio;
      }

      // 计算居中位置
      const x = (pageWidth - imgWidth) / 2;
      const y = (pageHeight - imgHeight) / 2;

      // 添加图像到PDF
      pdf.addImage(pngData, 'PNG', x, y, imgWidth, imgHeight);

      // 保存PDF文件，添加时间戳避免缓存
      const timestamp = new Date().getTime();
      console.log('准备保存PDF文件:', `knowledge-graph-${timestamp}.pdf`);
      pdf.save(`knowledge-graph-${timestamp}.pdf`);
      console.log('PDF导出成功');
    } catch (error: any) {
      console.error('PDF导出失败:', error);
      console.error('错误详情:', error.message);
      console.error('错误堆栈:', error.stack);
      alert('PDF导出失败，请重试\n错误原因: ' + (error.message || '未知错误'));
    }
  }
};

const exportAsJSON = () => {
  if (cy) {
    const elements = cy.elements().jsons();
    const dataStr = JSON.stringify(elements, null, 2);
    const dataBlob = new Blob([dataStr], { type: 'application/json' });

    const link = document.createElement('a');
    link.href = URL.createObjectURL(dataBlob);
    link.download = 'knowledge-graph.json';
    link.click();
  }
};

defineExpose({
  resetView,
  filterByLevel,
  searchNodes,
  exportGraph
});
</script>

<style scoped>
.graph-canvas {
  width: 100%;
  height: 100%;
  margin: 0;
  padding: 0;
  overflow: hidden;
}
</style>